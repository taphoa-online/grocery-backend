package com.grocery.product.domain;

import com.grocery.category.domain.CategoryRow;
import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductDetailResponse.CategoryRef;
import com.grocery.product.dto.PublicProductDetailResponse.ParentRef;
import com.grocery.product.dto.PublicProductListItem;
import com.grocery.product.dto.StockResponse;

import java.util.List;

/** Dựng dữ liệu trả về. Bản công khai không bao giờ chứa trường quản trị hay số tồn (FR-024). */
public final class ProductMapper {

	private ProductMapper() {
	}

	public static AdminProductResponse toAdmin(ProductRow p, StockRow stock, String categoryName) {
		return new AdminProductResponse(p.id(), p.categoryId(), categoryName, p.name(), p.slug(), p.description(),
				p.unit(), p.brand(), p.sku(), p.barcode(), p.price(), p.visible(), p.version(), toStock(stock),
				p.createdAt(), p.updatedAt());
	}

	public static AdminProductListItem toAdminItem(ProductRow p, StockRow stock, String categoryName) {
		return new AdminProductListItem(p.id(), p.categoryId(), categoryName, p.name(), p.slug(), p.unit(),
				p.brand(), p.sku(), p.barcode(), p.price(), p.visible(), p.version(), toStock(stock), p.createdAt(),
				p.updatedAt());
	}

	public static PublicProductListItem toPublicItem(ProductRow p, StockRow stock) {
		return new PublicProductListItem(p.name(), p.slug(), p.unit(), p.brand(), p.price(), stock.inStock(), null);
	}

	/** @param category danh mục của sản phẩm cùng danh mục cha (nếu có) */
	public static PublicProductDetailResponse toPublicDetail(ProductRow p, StockRow stock, Found category) {
		CategoryRow own = category.node().row();
		CategoryRow parent = category.parent();
		return new PublicProductDetailResponse(p.name(), p.slug(), p.description(), p.unit(), p.brand(), p.price(),
				stock.inStock(), List.of(), new CategoryRef(own.name(), own.slug(),
						parent == null ? null : new ParentRef(parent.name(), parent.slug())));
	}

	private static StockResponse toStock(StockRow stock) {
		return new StockResponse(stock.quantity(), stock.version(), stock.updatedAt());
	}

}
