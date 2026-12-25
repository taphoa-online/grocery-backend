package com.grocery.cart;

import com.grocery.cart.domain.CartContents;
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

	/** Đặt số lượng mới. Thứ tự kiểm tra theo hợp đồng: có trong giỏ → sản phẩm đang hiện → tồn kho. */
	CartResponse setQuantity(Optional<CartToken> token, String productSlug, int quantity);

	/** Bỏ món; món không có trong giỏ thì thôi, không phải lỗi. */
	CartResponse remove(Optional<CartToken> token, String productSlug);

	// ---------------------------------------------------------------- cho đơn hàng

	/** Nội dung giỏ để xem trang thanh toán: chỉ đọc, không khoá, không gia hạn. Chưa có giỏ → rỗng. */
	Optional<CartContents> contents(Optional<CartToken> token);

	/** Như {@link #contents} nhưng khoá giỏ tới hết transaction có sẵn: không ai sửa được giỏ trong lúc đặt hàng. */
	Optional<CartContents> lockForCheckout(Optional<CartToken> token);

	/** Làm trống giỏ sau khi đặt hàng, giữ mã giỏ. Phải gọi {@link #lockForCheckout} trước, cùng transaction. */
	void clear(long cartId);

	/** @param newToken mã giỏ vừa tạo; rỗng khi dùng giỏ đã có */
	record AddResult(CartResponse cart, Optional<CartToken> newToken) {
	}

}
