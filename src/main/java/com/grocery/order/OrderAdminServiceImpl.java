package com.grocery.order;

import com.grocery.auth.AuthService;
import com.grocery.common.error.BusinessException;
import com.grocery.common.time.VietnamDays;
import com.grocery.common.web.PageResponse;
import com.grocery.order.domain.HistoryRow;
import com.grocery.order.domain.OrderItemRow;
import com.grocery.order.domain.OrderMapper;
import com.grocery.order.domain.OrderSearch;
import com.grocery.order.domain.PaymentRow;
import com.grocery.order.dto.AdminOrderListItem;
import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.OrderFilter;
import com.grocery.product.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Nối dây cho đơn hàng ở CMS. Quy tắc nằm ở {@code order.domain}. */
@Service
class OrderAdminServiceImpl implements OrderAdminService {

	private final OrderRepository orders;

	private final OrderItemRepository items;

	private final PaymentRepository payments;

	private final OrderStatusHistoryRepository history;

	private final ProductService products;

	private final AuthService admins;

	private final TransactionTemplate readTx;

	OrderAdminServiceImpl(OrderRepository orders, OrderItemRepository items, PaymentRepository payments,
			OrderStatusHistoryRepository history, ProductService products, AuthService admins,
			PlatformTransactionManager transactionManager) {
		this.orders = orders;
		this.items = items;
		this.payments = payments;
		this.history = history;
		this.products = products;
		this.admins = admins;
		this.readTx = new TransactionTemplate(transactionManager);
		this.readTx.setReadOnly(true);
	}

	@Override
	public PageResponse<AdminOrderListItem> list(OrderFilter filter, int page, int size) {
		VietnamDays.Range days = VietnamDays.range(filter.from(), filter.to());
		return readTx.execute(s -> {
			Page<Order> found = orders.search(filter.status(), filter.paymentStatus(),
					OrderSearch.pattern(filter.keyword()), days.start(), days.end(),
					PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "id")));
			Map<Long, PaymentRow> paid = payments.findByOrderIdIn(found.map(Order::getId).toList())
				.stream()
				.collect(Collectors.toMap(Payment::getOrderId, Payment::toRow));
			List<AdminOrderListItem> rows = found.getContent()
				.stream()
				.map(o -> OrderMapper.toAdminItem(o.toRow(), paid.get(o.getId())))
				.toList();
			return PageResponse.of(rows, page, size, found.getTotalElements());
		});
	}

	@Override
	public AdminOrderResponse get(long id) {
		return readTx.execute(s -> {
			Order order = orders.findById(id)
				.orElseThrow(() -> new BusinessException(OrderErrorCode.ORDER_NOT_FOUND));
			List<OrderItemRow> rows = items.findByOrderIdOrderById(id).stream().map(OrderItem::toRow).toList();
			List<HistoryRow> events = history.findByOrderIdOrderById(id)
				.stream()
				.map(OrderStatusHistory::toRow)
				.toList();
			return OrderMapper.toAdmin(order.toRow(), rows, payments.findByOrderId(id).orElseThrow().toRow(), events,
					products.cartProducts(rows.stream().map(OrderItemRow::productId).toList()),
					admins.displayNames(events.stream().map(HistoryRow::adminId).filter(Objects::nonNull).distinct().toList()));
		});
	}

}
