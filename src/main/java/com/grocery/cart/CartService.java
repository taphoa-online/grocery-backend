package com.grocery.cart;

import com.grocery.cart.domain.CartToken;
import com.grocery.cart.dto.AddCartItemRequest;
import com.grocery.cart.dto.CartResponse;

import java.util.Optional;

/**
 * Hợp đồng nghiệp vụ giỏ hàng của khách vãng lai. Cài đặt ở {@link CartServiceImpl}.
 * <p>
 * Mã giỏ rỗng, lạ hoặc hết hạn đều được coi là chưa có giỏ. Mọi thao tác ghi khoá dòng giỏ trước, trả giỏ sau thao tác.
 */
public interface CartService {

	/** Chỉ đọc: không tạo giỏ, không gia hạn. */
	CartResponse get(Optional<CartToken> token);

	/**
	 * Thêm món, chưa có giỏ thì tạo. Thứ tự kiểm tra theo hợp đồng: sản phẩm → số món → số lượng mỗi món → tồn kho.
	 */
	AddResult add(Optional<CartToken> token, AddCartItemRequest req);

	/** @param newToken mã giỏ vừa tạo; rỗng khi dùng giỏ đã có */
	record AddResult(CartResponse cart, Optional<CartToken> newToken) {
	}

}
