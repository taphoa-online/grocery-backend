package com.grocery.order;

import com.grocery.auth.CurrentAdmin;
import com.grocery.common.web.PageResponse;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentStatus;
import com.grocery.order.dto.AdminOrderListItem;
import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.ChangeOrderStatusRequest;
import com.grocery.order.dto.ChangePaymentRequest;
import com.grocery.order.dto.OrderFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** API quản trị đơn hàng (docs/api/orders.md). Chỉ nối dây tới {@link OrderAdminService}. */
@RestController
@RequestMapping("/api/admin/orders")
class OrderAdminController {

	private final OrderAdminService service;

	OrderAdminController(OrderAdminService service) {
		this.service = service;
	}

	@GetMapping
	PageResponse<AdminOrderListItem> list(
			@RequestParam(defaultValue = "1") @Min(1) @Max(PageResponse.MAX_PAGE) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size,
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(required = false) PaymentStatus paymentStatus,
			@RequestParam(required = false) @Size(max = 100) String q, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return service.list(new OrderFilter(status, paymentStatus, q, from, to), page, size);
	}

	@GetMapping("/{id}")
	AdminOrderResponse get(@PathVariable long id) {
		return service.get(id);
	}

	@PutMapping("/{id}/status")
	AdminOrderResponse changeStatus(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ChangeOrderStatusRequest req) {
		return service.changeStatus(id, CurrentAdmin.id(jwt), req);
	}

	@PutMapping("/{id}/payment")
	AdminOrderResponse changePayment(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ChangePaymentRequest req) {
		return service.changePayment(id, CurrentAdmin.id(jwt), req);
	}

}
