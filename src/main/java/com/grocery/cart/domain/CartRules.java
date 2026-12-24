package com.grocery.cart.domain;

import com.grocery.cart.CartErrorCode;
import com.grocery.cart.domain.AddPlan.AlreadyAdded;
import com.grocery.cart.domain.AddPlan.Rejected;
import com.grocery.cart.domain.AddPlan.SetQuantity;
import com.grocery.common.error.ConstraintReasonMapper;
import com.grocery.common.error.FieldErrorItem;
import com.grocery.common.error.RuleViolation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Quy tắc thêm và sửa món trong giỏ. Tồn kho chỉ được so, không bị trừ hay giữ. */
public final class CartRules {

	public static final int MAX_ITEMS = 50;

	public static final int MAX_QUANTITY = 99;

	private CartRules() {
	}

	/**
	 * Thêm {@code quantity} vào món, cộng dồn với số đang có. Thứ tự kiểm theo hợp đồng: số món → số lượng mỗi món →
	 * tồn kho.
	 *
	 * @param current   món đang có trong giỏ, {@code null} nếu chưa có
	 * @param addKey    khoá của lần thêm này; trùng với lần gần nhất nghĩa là client gửi lại
	 * @param quantity  số thêm vào, đã kiểm trong khoảng 1 – {@link #MAX_QUANTITY}
	 * @param itemCount số món đang có trong giỏ
	 * @param stock     số tồn hiện tại
	 */
	public static AddPlan planAdd(CartItemRow current, UUID addKey, int quantity, long itemCount, int stock) {
		// Kiểm trước mọi quy tắc: lần thêm đã ghi thì gửi lại phải thành công, kể cả khi hàng vừa hết.
		if (current != null && addKey.equals(current.lastAddKey())) {
			return new AlreadyAdded();
		}
		if (current == null && itemCount >= MAX_ITEMS) {
			return rejected(CartErrorCode.CART_ITEM_LIMIT_REACHED, MAX_ITEMS);
		}
		int total = (current == null ? 0 : current.quantity()) + quantity;
		if (total > MAX_QUANTITY) {
			return rejected(CartErrorCode.CART_QUANTITY_LIMIT_REACHED, MAX_QUANTITY);
		}
		return checkQuantity(total, stock).<AddPlan>map(Rejected::new).orElseGet(() -> new SetQuantity(total));
	}

	/** Số lượng khách muốn có trong giỏ so với tồn kho. */
	public static Optional<RuleViolation> checkQuantity(int quantity, int stock) {
		return quantity <= stock ? Optional.empty()
				: Optional.of(violation(CartErrorCode.CART_STOCK_INSUFFICIENT, stock));
	}

	/**
	 * Lỗi theo trường đi kèm vi phạm: thiếu hàng thì cho biết còn bao nhiêu, theo dạng lỗi nhập liệu của ô số lượng.
	 * Đây là chỗ duy nhất khách biết số tồn, và chỉ khi đặt quá.
	 */
	public static List<FieldErrorItem> fieldErrors(RuleViolation violation) {
		return violation.code() == CartErrorCode.CART_STOCK_INSUFFICIENT
				? List.of(new FieldErrorItem("quantity", ConstraintReasonMapper.MAX, violation.params(), null))
				: List.of();
	}

	private static AddPlan rejected(CartErrorCode code, int max) {
		return new Rejected(violation(code, max));
	}

	private static RuleViolation violation(CartErrorCode code, int max) {
		return new RuleViolation(code, Map.of("max", max));
	}

}
