package com.grocery.cart.domain;

import com.grocery.common.error.RuleViolation;

/** Kết quả {@link CartRules#planAdd}. */
public sealed interface AddPlan {

	/** Ghi {@code quantity} làm số lượng mới của món (đã cộng dồn). */
	record SetQuantity(int quantity) implements AddPlan {
	}

	/** Lần thêm này đã được ghi trước đó: trả giỏ hiện tại, không ghi gì. */
	record AlreadyAdded() implements AddPlan {
	}

	record Rejected(RuleViolation violation) implements AddPlan {
	}

}
