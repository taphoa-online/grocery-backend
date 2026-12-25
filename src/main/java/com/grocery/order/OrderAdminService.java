package com.grocery.order;

import com.grocery.common.web.PageResponse;
import com.grocery.order.dto.AdminOrderListItem;
import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.OrderFilter;

/** Hợp đồng nghiệp vụ đơn hàng của cửa hàng (CMS). Cài đặt ở {@link OrderAdminServiceImpl}. */
public interface OrderAdminService {

	/** Mới nhất trước. */
	PageResponse<AdminOrderListItem> list(OrderFilter filter, int page, int size);

	AdminOrderResponse get(long id);

}
