package com.grocery.order;

import com.grocery.cart.CartService;
import com.grocery.cart.domain.CartContents;
import com.grocery.cart.domain.CartItemRow;
import com.grocery.cart.domain.CartMapper;
import com.grocery.cart.domain.CartToken;
import com.grocery.cart.dto.CartResponse;
import com.grocery.common.error.BusinessException;
import com.grocery.common.error.RuleViolation;
import com.grocery.order.Order.Money;
import com.grocery.order.Order.Recipient;
import com.grocery.order.domain.BankAccount;
import com.grocery.order.domain.CheckoutMapper;
import com.grocery.order.domain.OrderAction;
import com.grocery.order.domain.OrderActor;
import com.grocery.order.domain.OrderCode;
import com.grocery.order.domain.OrderDecision.Change;
import com.grocery.order.domain.OrderDecision.Nothing;
import com.grocery.order.domain.OrderDecision.Rejected;
import com.grocery.order.domain.OrderEvent;
import com.grocery.order.domain.OrderFlow;
import com.grocery.order.domain.OrderItemRow;
import com.grocery.order.domain.OrderMapper;
import com.grocery.order.domain.OrderRules;
import com.grocery.order.domain.OrderSearch;
import com.grocery.order.domain.OrderState;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentDeadline;
import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentRow;
import com.grocery.order.domain.PaymentStatus;
import com.grocery.order.domain.Quote;
import com.grocery.order.domain.QuoteLine;
import com.grocery.order.domain.ShippingPolicy;
import com.grocery.order.dto.CheckoutResponse;
import com.grocery.order.dto.OrderResponse;
import com.grocery.order.dto.PlaceOrderRequest;
import com.grocery.product.ProductService;
import com.grocery.product.domain.SellableProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nối dây cho đơn hàng: khoá → đọc → gọi hàm pure → ghi, commit rồi mới đọc lại đơn để trả về.
 * <p>
 * Thứ tự khoá luôn là: dòng giỏ hoặc dòng đơn → dòng sản phẩm → dòng tồn kho. Log chỉ có id và mã đơn, không bao giờ có tên, số điện
 * thoại, địa chỉ.
 */
@Service
class OrderServiceImpl implements OrderService {

	private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

	private static final int MAX_ATTEMPTS = 3;

	private final OrderRepository orders;

	private final OrderItemRepository items;

	private final PaymentRepository payments;

	private final OrderStatusHistoryRepository history;

	private final CartService carts;

	private final ProductService products;

	private final ShippingPolicy shipping;

	private final Optional<BankAccount> bank;

	private final List<PaymentMethod> methods;

	private final Clock clock;

	private final TransactionTemplate tx;

	private final TransactionTemplate readTx;

	private final SecureRandom random = new SecureRandom();

	OrderServiceImpl(OrderRepository orders, OrderItemRepository items, PaymentRepository payments,
			OrderStatusHistoryRepository history, CartService carts, ProductService products, OrderProperties properties,
			Clock clock, PlatformTransactionManager transactionManager) {
		this.orders = orders;
		this.items = items;
		this.payments = payments;
		this.history = history;
		this.carts = carts;
		this.products = products;
		this.shipping = properties.shippingPolicy();
		this.bank = properties.bankAccount();
		this.methods = OrderRules.availableMethods(bank.isPresent());
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
		this.readTx = new TransactionTemplate(transactionManager);
		this.readTx.setReadOnly(true);
		if (properties.bankMisconfigured()) {
			log.warn("order.bank.invalid — ORDER_BANK_* thiếu hoặc sai định dạng, khách chỉ chọn được COD");
		}
	}

	@Override
	public CheckoutResponse checkout(Optional<CartToken> token) {
		return readTx.execute(s -> {
			Optional<CartContents> contents = carts.contents(token);
			List<CartItemRow> rows = rowsOf(contents);
			Map<Long, SellableProduct> current = products.cartProducts(productIds(rows));
			CartResponse cart = toCart(contents, current);
			return CheckoutMapper.toResponse(cart, CheckoutMapper.quote(cart, rows, current, shipping), shipping, methods);
		});
	}

	/**
	 * Khoá giỏ đã xếp hàng các lần gửi của cùng một giỏ. Còn lại hai trường hợp đụng ràng buộc UNIQUE: cùng khoá gửi lại
	 * tới từ hai giỏ khác nhau, hoặc mã đơn ngẫu nhiên trùng. Cả hai chỉ cần chạy lại từ đầu.
	 */
	@Override
	public PlaceResult place(Optional<CartToken> token, PlaceOrderRequest req) {
		for (int attempt = 1;; attempt++) {
			try {
				Placed placed = tx.execute(s -> placeOnce(token, req));
				return new PlaceResult(read(placed.orderId()), placed.created());
			}
			catch (DataIntegrityViolationException ex) {
				if (attempt == MAX_ATTEMPTS) {
					throw ex;
				}
				log.warn("order.place.retry attempt={}", attempt);
			}
		}
	}

	private record Placed(long orderId, boolean created) {
	}

	private Placed placeOnce(Optional<CartToken> token, PlaceOrderRequest req) {
		Optional<CartContents> contents = carts.lockForCheckout(token);
		// Kiểm trước mọi quy tắc và sau khi khoá giỏ: đơn đã ghi thì gửi lại phải nhận đúng đơn đó, dù giỏ đã trống.
		UUID key = UUID.fromString(req.idempotencyKey());
		Optional<Order> existing = orders.findByIdempotencyKey(key);
		if (existing.isPresent()) {
			throwIf(OrderRules.checkReplay(existing.get().getPhone(), req.phone()));
			return new Placed(existing.get().getId(), false);
		}

		List<CartItemRow> rows = rowsOf(contents);
		Map<Long, SellableProduct> current = products.lockForOrder(productIds(rows));
		CartResponse cart = toCart(contents, current);
		throwIf(OrderRules.checkCart(cart.itemCount(), cart.readyToCheckout()));
		Quote quote = CheckoutMapper.quote(cart, rows, current, shipping).orElseThrow();
		throwIf(OrderRules.checkPlace(req.quoteId(), quote, req.paymentMethod(), methods,
				orders.countByPhoneAndStatus(req.phone(), OrderStatus.PENDING)));

		long orderId = save(req, key, quote);
		products.takeStock(quote.lines().stream().collect(Collectors.toMap(QuoteLine::productId, QuoteLine::quantity)));
		carts.clear(contents.orElseThrow().cartId());
		return new Placed(orderId, true);
	}

	private long save(PlaceOrderRequest req, UUID key, Quote quote) {
		Instant now = clock.instant();
		OrderCode code = OrderCode.of(random.ints(OrderCode.RANDOM_LENGTH, 0, OrderCode.ALPHABET_SIZE).toArray());
		Order order = orders.save(new Order(code.value(),
				new Recipient(req.recipientName(), req.phone(), req.addressLine(), req.ward(), req.province(), req.note()),
				new Money(quote.subtotal(), quote.discountTotal(), quote.shippingFee(), quote.grandTotal()),
				PaymentDeadline.of(now, req.paymentMethod()), key,
				OrderSearch.text(code, req.phone(), req.recipientName()), now));
		long id = order.getId();
		items.saveAll(quote.lines()
			.stream()
			.map(l -> new OrderItem(id, l.productId(), l.name(), l.sku(), l.unit(), l.unitPrice(), l.quantity()))
			.toList());
		payments.save(new Payment(id, req.paymentMethod(), quote.grandTotal(), now));
		history.save(new OrderStatusHistory(id, OrderEvent.PLACED, null, OrderStatus.PENDING, PaymentStatus.PENDING,
				OrderActor.CUSTOMER, null, null, now));
		log.info("order.placed orderId={} code={} method={} items={} total={}", id, code.value(), req.paymentMethod(),
				quote.lines().size(), quote.grandTotal());
		return id;
	}

	@Override
	public OrderResponse lookup(String code, String phone) {
		return OrderCode.parse(code)
			.flatMap(c -> orders.findByCode(c.value()))
			.filter(o -> o.getPhone().equals(phone))
			.map(o -> read(o.getId()))
			.orElseThrow(OrderServiceImpl::notFound);
	}

	@Override
	public OrderResponse cancel(String code, String phone) {
		long orderId = tx.execute(s -> {
			Order order = OrderCode.parse(code)
				.flatMap(c -> orders.findForUpdate(c.value()))
				.filter(o -> o.getPhone().equals(phone))
				.orElseThrow(OrderServiceImpl::notFound);
			act(order, OrderAction.CANCEL, OrderActor.CUSTOMER);
			return order.getId();
		});
		return read(orderId);
	}

	@Override
	public boolean cancelIfOverdue(long orderId) {
		return tx.execute(s -> orders.findForUpdate(orderId)
			.filter(o -> PaymentDeadline.isOverdue(o.getPaymentDueAt(), clock.instant()))
			.map(o -> act(o, OrderAction.CANCEL, OrderActor.SYSTEM))
			.orElse(false));
	}

	/**
	 * Thao tác trên đơn đã khoá: quyết định → ghi đơn, thanh toán, lịch sử → hoàn tồn nếu cần.
	 *
	 * @return {@code false} khi không có gì phải làm
	 */
	private boolean act(Order order, OrderAction action, OrderActor actor) {
		Payment payment = payments.findByOrderId(order.getId()).orElseThrow();
		OrderStatus before = order.getStatus();
		PaymentRow paid = payment.toRow();
		return switch (OrderFlow.decide(new OrderState(before, paid.method(), paid.status()), action, actor)) {
			case Rejected(RuleViolation violation) -> throw new BusinessException(violation.code(), violation.params());
			case Nothing() -> false;
			case Change change -> {
				Instant now = clock.instant();
				order.changeStatus(change.status(), now);
				payment.changeStatus(change.payment(), now);
				history.save(new OrderStatusHistory(order.getId(), change.event(), before, change.status(),
						change.payment(), actor, null, null, now));
				if (change.returnStock()) {
					products.giveBackStock(itemsOf(order.getId()).stream()
						.collect(Collectors.toMap(OrderItemRow::productId, OrderItemRow::quantity)));
				}
				log.info("order.changed orderId={} event={} status={}->{} payment={}->{} actor={}", order.getId(),
						change.event(), before, change.status(), paid.status(), change.payment(), actor);
				yield true;
			}
		};
	}

	// ---------------------------------------------------------------- tiện ích nối dây

	private OrderResponse read(long orderId) {
		return readTx.execute(s -> {
			Order order = orders.findById(orderId).orElseThrow();
			List<OrderItemRow> rows = itemsOf(orderId);
			return OrderMapper.toPublic(order.toRow(), rows, payments.findByOrderId(orderId).orElseThrow().toRow(),
					history.findByOrderIdOrderById(orderId).stream().map(OrderStatusHistory::toRow).toList(),
					products.cartProducts(rows.stream().map(OrderItemRow::productId).toList()), bank);
		});
	}

	private List<OrderItemRow> itemsOf(long orderId) {
		return items.findByOrderIdOrderById(orderId).stream().map(OrderItem::toRow).toList();
	}

	private static List<CartItemRow> rowsOf(Optional<CartContents> contents) {
		return contents.map(CartContents::rows).orElse(List.of());
	}

	private static List<Long> productIds(List<CartItemRow> rows) {
		return rows.stream().map(CartItemRow::productId).toList();
	}

	private static CartResponse toCart(Optional<CartContents> contents, Map<Long, SellableProduct> current) {
		return contents.map(c -> CartMapper.toResponse(c.rows(), current, c.expiresAt())).orElseGet(CartMapper::empty);
	}

	private static BusinessException notFound() {
		return new BusinessException(OrderErrorCode.ORDER_NOT_FOUND);
	}

	private static void throwIf(Optional<RuleViolation> violation) {
		violation.ifPresent(v -> {
			throw new BusinessException(v.code(), v.params());
		});
	}

}
