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
 * Body {@code PUT /api/admin/products/{id}}: gửi đủ các trường sửa được, trừ tồn kho (có endpoint riêng). Chuẩn
 * hoá và kiểu số như {@link CreateProductRequest}.
 *
 * @param sku     bắt buộc — khi sửa không tự sinh
 * @param version bắt buộc — {@code version} đã đọc, để phát hiện sửa đè (FR-011)
 */
public record UpdateProductRequest(@NotBlank @Size(max = 200) String name, @NotNull Long categoryId,
		@Size(max = 5000) String description, @NotBlank @Size(max = 30) String unit, @Size(max = 100) String brand,
		@NotNull @Size(max = Skus.MAX_LENGTH) @Pattern(regexp = Skus.PATTERN) String sku,
		@Pattern(regexp = Barcodes.PATTERN) String barcode,
		@NotNull @Digits(integer = 18, fraction = 0) @Min(1) @Max(1_000_000_000) BigDecimal price,
		@NotNull Boolean visible, @NotNull Long version) {

	public UpdateProductRequest {
		name = Texts.normalize(name);
		description = Texts.normalizeMultiline(description);
		unit = Texts.normalize(unit);
		brand = Texts.normalizeToNull(brand);
		sku = Skus.normalize(sku);
		barcode = Barcodes.normalize(barcode);
	}

}
