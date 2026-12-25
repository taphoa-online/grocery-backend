package com.grocery.order.dto;

import com.grocery.common.text.Phones;
import com.grocery.common.text.Texts;
import com.grocery.order.domain.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body {@code POST /api/orders}. Chuỗi được chuẩn hoá ngay khi tạo record nên ràng buộc áp lên giá trị đã chuẩn hoá.
 *
 * @param quoteId        bảng giá khách đã xem ở trang thanh toán
 * @param idempotencyKey UUID cho một lần khách bấm "Đặt hàng"; gửi lại cùng khoá thì nhận lại đơn đã tạo
 */
public record PlaceOrderRequest(@NotNull @Pattern(regexp = "[0-9a-f]{64}") String quoteId,
		@NotNull @Pattern(
				regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String idempotencyKey,
		@NotNull PaymentMethod paymentMethod,
		@NotBlank @Size(max = 100) @Pattern(regexp = ONE_LINE) String recipientName,
		@NotNull @Pattern(regexp = Phones.PATTERN) String phone,
		@NotBlank @Size(max = 200) @Pattern(regexp = ONE_LINE) String addressLine,
		@NotBlank @Size(max = 100) @Pattern(regexp = ONE_LINE) String ward,
		@NotBlank @Size(max = 100) @Pattern(regexp = ONE_LINE) String province,
		@Size(max = 500) @Pattern(regexp = MULTILINE) String note) {

	/** Cấm ký tự điều khiển và nửa ký tự Unicode lẻ: PostgreSQL không lưu được, sẽ thành lỗi 500. */
	private static final String ONE_LINE = "[^\\p{Cntrl}\\p{Cs}]*";

	/** Cho phép xuống dòng. Một tập ký tự duy nhất, không lồng nhóm lặp: chuỗi dài cố ý cũng kiểm trong tích tắc. */
	private static final String MULTILINE = "[\\P{Cntrl}\\r\\n\\t&&[^\\p{Cs}]]*";

	public PlaceOrderRequest {
		recipientName = Texts.normalize(recipientName);
		phone = Phones.normalize(phone);
		addressLine = Texts.normalize(addressLine);
		ward = Texts.normalize(ward);
		province = Texts.normalize(province);
		note = Texts.normalizeMultiline(note);
	}

	/** Không in tên, số điện thoại, địa chỉ: đối tượng này có thể bị đưa vào log lỗi. */
	@Override
	public String toString() {
		return "PlaceOrderRequest[***]";
	}

}
