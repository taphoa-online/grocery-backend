package com.grocery.order.dto;

import com.grocery.common.text.Phones;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Body tra cứu và huỷ đơn: số điện thoại chứng minh khách là người đặt. */
public record OrderPhoneRequest(@NotNull @Pattern(regexp = Phones.PATTERN) String phone) {

	public OrderPhoneRequest {
		phone = Phones.normalize(phone);
	}

	/** Không in số điện thoại: đối tượng này có thể bị đưa vào log lỗi. */
	@Override
	public String toString() {
		return "OrderPhoneRequest[***]";
	}

}
