package com.grocery.order;

import com.grocery.common.web.PageResponse;
import com.grocery.order.dto.AdminOrderListItem;
import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.ChangeOrderStatusRequest;
import com.grocery.order.dto.ChangePaymentRequest;
import com.grocery.order.dto.OrderFilter;

/** Hợp đồng nghiệp vụ đơn hàng của cửa hàng (CMS). Cài đặt ở {@link OrderAdminServiceImpl}. */
public interface OrderAdminService {

	/** Mới nhất trước. */
	PageResponse<AdminOrderListItem> list(OrderFilter filter, int page, int size);

	AdminOrderResponse get(long id);

	/** Thứ tự kiểm theo hợp đồng: lý do khi huỷ → có đơn → version → trạng thái cho phép. */
	AdminOrderResponse changeStatus(long id, long adminId, ChangeOrderStatusRequest req);

	/** Ghi nhận đã nhận hoặc đã hoàn tiền chuyển khoản. Hệ thống chỉ ghi lại, không chuyển tiền. */
	AdminOrderResponse changePayment(long id, long adminId, ChangePaymentRequest req);

}
