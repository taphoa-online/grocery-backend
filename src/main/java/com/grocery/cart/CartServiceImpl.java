package com.grocery.cart;

import com.grocery.cart.domain.AddPlan;
import com.grocery.cart.domain.AddPlan.AlreadyAdded;
import com.grocery.cart.domain.AddPlan.Rejected;
import com.grocery.cart.domain.AddPlan.SetQuantity;
import com.grocery.cart.domain.CartContents;
import com.grocery.cart.domain.CartExpiry;
import com.grocery.cart.domain.CartItemRow;
import com.grocery.cart.domain.CartMapper;
import com.grocery.cart.domain.CartRules;
import com.grocery.cart.domain.CartToken;
import com.grocery.cart.dto.AddCartItemRequest;
import com.grocery.cart.dto.CartResponse;
import com.grocery.common.error.BusinessException;
import com.grocery.common.error.RuleViolation;
import com.grocery.common.security.SecretTokens;
import com.grocery.product.ProductErrorCode;
import com.grocery.product.ProductService;
import com.grocery.product.domain.SellableProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Nối dây cho giỏ hàng: khoá → đọc → gọi hàm pure → ghi, commit rồi mới đọc lại giỏ để trả về.
 * <p>
 * Thứ tự khoá luôn là: dòng giỏ → dòng sản phẩm → dòng món. Log chỉ có id giỏ, không bao giờ có mã giỏ.
 */
@Service
class CartServiceImpl implements CartService {

	private static final Logger log = LoggerFactory.getLogger(CartServiceImpl.class);

	private final CartRepository carts;

	private final CartItemRepository items;

	private final ProductService products;

	private final Clock clock;

	private final TransactionTemplate tx;

	private final TransactionTemplate readTx;

	private final SecureRandom random = new SecureRandom();

	CartServiceImpl(CartRepository carts, CartItemRepository items, ProductService products, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.carts = carts;
		this.items = items;
		this.products = products;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
		this.readTx = new TransactionTemplate(transactionManager);
		this.readTx.setReadOnly(true);
	}

	@Override
	public CartResponse get(Optional<CartToken> token) {
		return token.map(this::read).orElseGet(CartMapper::empty);
	}

	@Override
	public AddResult add(Optional<CartToken> token, AddCartItemRequest req) {
		Optional<CartToken> newToken = tx.execute(s -> addItem(token, req));
		return new AddResult(get(newToken.or(() -> token)), newToken);
	}

	@Override
	public CartResponse setQuantity(Optional<CartToken> token, String productSlug, int quantity) {
		tx.executeWithoutResult(s -> {
			Cart cart = lockActive(token).orElseThrow(CartServiceImpl::itemNotFound);
			SellableProduct product = products.lockForCart(productSlug).orElseThrow(CartServiceImpl::itemNotFound);
			CartItem item = items.findByCartIdAndProductId(cart.getId(), product.id())
				.orElseThrow(CartServiceImpl::itemNotFound);
			if (!product.visible()) {
				throw productNotFound();
			}
			CartRules.checkQuantity(quantity, product.stock()).ifPresent(violation -> {
				throw rejected(violation);
			});
			Instant now = clock.instant();
			int before = item.toRow().quantity();
			item.setQuantity(quantity, product.price(), now);
			cart.extend(CartExpiry.next(now), now);
			log.info("cart.item.updated cartId={} productId={} quantity={}->{}", cart.getId(), product.id(), before,
					quantity);
		});
		return get(token);
	}

	@Override
	public CartResponse remove(Optional<CartToken> token, String productSlug) {
		tx.executeWithoutResult(s -> lockActive(token).ifPresent(cart -> {
			// Sản phẩm đã bị xoá hẳn thì món cũng đã mất theo.
			products.lockForCart(productSlug)
				.flatMap(p -> items.findByCartIdAndProductId(cart.getId(), p.id()))
				.ifPresent(item -> {
					items.delete(item);
					log.info("cart.item.removed cartId={} productId={} quantity={}->0", cart.getId(),
							item.toRow().productId(), item.toRow().quantity());
				});
			Instant now = clock.instant();
			cart.extend(CartExpiry.next(now), now);
		}));
		return get(token);
	}

	@Transactional(readOnly = true)
	@Override
	public Optional<CartContents> contents(Optional<CartToken> token) {
		return token.flatMap(t -> carts.findByTokenHash(t.hash())).filter(this::isActive).map(this::toContents);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public Optional<CartContents> lockForCheckout(Optional<CartToken> token) {
		return lockActive(token).map(this::toContents);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public void clear(long cartId) {
		log.info("cart.cleared cartId={} items={}", cartId, items.deleteAllOf(cartId));
	}

	/** Trả mã giỏ mới nếu phải tạo giỏ. */
	private Optional<CartToken> addItem(Optional<CartToken> token, AddCartItemRequest req) {
		Optional<Cart> existing = lockActive(token);
		SellableProduct product = lockVisibleProduct(req.productSlug());
		Optional<CartItem> current = existing.flatMap(c -> items.findByCartIdAndProductId(c.getId(), product.id()));
		long itemCount = existing.map(c -> items.countByCartId(c.getId())).orElse(0L);

		UUID addKey = UUID.fromString(req.idempotencyKey());
		AddPlan plan = CartRules.planAdd(current.map(CartItem::toRow).orElse(null), addKey,
				req.quantity().intValueExact(), itemCount, product.stock());
		return switch (plan) {
			case AlreadyAdded() -> Optional.empty();
			case Rejected(RuleViolation violation) -> throw rejected(violation);
			case SetQuantity(int quantity) -> {
				Instant now = clock.instant();
				Optional<CartToken> newToken = existing.isPresent() ? Optional.empty() : Optional.of(newToken());
				Cart cart = existing.orElseGet(() -> create(newToken.orElseThrow(), now));
				cart.extend(CartExpiry.next(now), now);
				int before = current.map(i -> i.toRow().quantity()).orElse(0);
				current.ifPresentOrElse(i -> i.add(quantity, product.price(), addKey, now),
						() -> items.save(new CartItem(cart.getId(), product.id(), quantity, product.price(), addKey, now)));
				log.info("cart.item.added cartId={} productId={} quantity={}->{}", cart.getId(), product.id(), before,
						quantity);
				yield newToken;
			}
		};
	}

	// ---------------------------------------------------------------- tiện ích nối dây

	/** Giỏ còn hạn của mã này, đã khoá. Giờ lấy sau khi có khoá vì có thể đã phải chờ. */
	private Optional<Cart> lockActive(Optional<CartToken> token) {
		return token.flatMap(t -> carts.findForUpdate(t.hash())).filter(this::isActive);
	}

	private boolean isActive(Cart cart) {
		return CartExpiry.isActive(cart.getExpiresAt(), clock.instant());
	}

	private SellableProduct lockVisibleProduct(String slug) {
		return products.lockForCart(slug)
			.filter(SellableProduct::visible)
			.orElseThrow(CartServiceImpl::productNotFound);
	}

	private Cart create(CartToken token, Instant now) {
		Cart cart = carts.save(new Cart(token.hash(), CartExpiry.next(now), now));
		log.info("cart.created cartId={}", cart.getId());
		return cart;
	}

	/** Luôn sinh mã mới, không bao giờ dùng mã lạ client gửi lên. */
	private CartToken newToken() {
		byte[] bytes = new byte[SecretTokens.BYTES];
		random.nextBytes(bytes);
		return CartToken.of(bytes);
	}

	private CartResponse read(CartToken token) {
		return readTx.execute(s -> contents(Optional.of(token))
			.map(c -> CartMapper.toResponse(c.rows(),
					products.cartProducts(c.rows().stream().map(CartItemRow::productId).toList()), c.expiresAt()))
			.orElseGet(CartMapper::empty));
	}

	private CartContents toContents(Cart cart) {
		return new CartContents(cart.getId(),
				items.findByCartIdOrderById(cart.getId()).stream().map(CartItem::toRow).toList(), cart.getExpiresAt());
	}

	private static BusinessException productNotFound() {
		return new BusinessException(ProductErrorCode.PRODUCT_NOT_FOUND);
	}

	private static BusinessException itemNotFound() {
		return new BusinessException(CartErrorCode.CART_ITEM_NOT_FOUND);
	}

	private static BusinessException rejected(RuleViolation violation) {
		return new BusinessException(violation.code(), violation.params(), CartRules.fieldErrors(violation));
	}

}
