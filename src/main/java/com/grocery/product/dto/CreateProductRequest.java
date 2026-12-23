package com.grocery.product.dto;

import com.grocery.common.text.Texts;
import com.grocery.product.domain.Barcodes;
import com.grocery.product.domain.Skus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Body {@code POST /api/admin/products}. Chuỗi được chuẩn hoá ngay khi tạo record nên ràng buộc áp lên giá trị
 * đã chuẩn hoá. Số nhận bằng {@code BigDecimal} vì nếu nhận bằng {@code long}, phần lẻ có thể bị cắt lặng lẽ
 * thay vì báo lỗi.
 *
 * @param stock   số tồn ban đầu; {@code null} = 0
 * @param sku     {@code null} = hệ thống tự sinh
 * @param visible {@code null} = hiện
 */
public record CreateProductRequest(@NotBlank @Size(max = 200) String name, @NotNull Long categoryId,
		@Size(max = 5000) String description, @NotBlank @Size(max = 30) String unit, @Size(max = 100) String brand,
		@Size(max = Skus.MAX_LENGTH) @Pattern(regexp = Skus.PATTERN) String sku,
		@Pattern(regexp = Barcodes.PATTERN) String barcode,
		@NotNull @Digits(integer = 18, fraction = 0) @Min(1) @Max(1_000_000_000) BigDecimal price,
		@Digits(integer = 18, fraction = 0) @Min(0) @Max(1_000_000) BigDecimal stock, Boolean visible) {

	public CreateProductRequest {
		name = Texts.normalize(name);
		description = Texts.normalizeMultiline(description);
		unit = Texts.normalize(unit);
		brand = Texts.normalizeToNull(brand);
		sku = Skus.normalize(sku);
		barcode = Barcodes.normalize(barcode);
		stock = stock == null ? BigDecimal.ZERO : stock;
		visible = visible == null || visible;
	}

}
