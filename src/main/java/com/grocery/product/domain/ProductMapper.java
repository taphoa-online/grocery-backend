package com.grocery.product.domain;

import com.grocery.category.domain.CategoryRow;
import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.ImageResponse;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductDetailResponse.CategoryRef;
import com.grocery.product.dto.PublicProductDetailResponse.ParentRef;
import com.grocery.product.dto.PublicProductListItem;
import com.grocery.product.dto.StockResponse;
import com.grocery.product.image.domain.ImageFiles;
import com.grocery.product.image.domain.ImageRow;

import java.util.List;
import java.util.Set;

/** Dựng dữ liệu trả về. Bản công khai không bao giờ chứa trường quản trị hay số tồn (FR-024). */
public final class ProductMapper {

	private ProductMapper() {
	}

	public static AdminProductResponse toAdmin(ProductRow p, StockRow stock, List<ImageRow> images,
			String categoryName) {
		return new AdminProductResponse(p.id(), p.categoryId(), categoryName, p.name(), p.slug(), p.description(),
				p.unit(), p.brand(), p.sku(), p.barcode(), p.price(), p.visible(), p.version(), toStock(stock),
				toImages(images), p.createdAt(), p.updatedAt());
	}

	public static AdminProductListItem toAdminItem(ProductRow p, StockRow stock, List<ImageRow> images,
			String categoryName) {
		return new AdminProductListItem(p.id(), p.categoryId(), categoryName, p.name(), p.slug(), p.unit(),
				p.brand(), p.sku(), p.barcode(), p.price(), p.visible(), p.version(), toStock(stock),
				toImages(images), p.createdAt(), p.updatedAt());
	}

	/** @param images đúng thứ tự hiển thị; ảnh đầu tiên là ảnh đại diện */
	public static PublicProductListItem toPublicItem(ProductRow p, StockRow stock, List<ImageRow> images) {
		return new PublicProductListItem(p.name(), p.slug(), p.unit(), p.brand(), p.price(), stock.inStock(),
				coverUrl(images));
	}

	/** @param visibleCategoryIds mọi danh mục khách thấy được */
	public static SellableProduct toSellable(ProductRow p, StockRow stock, List<ImageRow> images,
			Set<Long> visibleCategoryIds) {
		return new SellableProduct(p.id(), p.slug(), p.name(), p.sku(), p.unit(), coverUrl(images), p.price(),
				p.visible() && visibleCategoryIds.contains(p.categoryId()), stock.quantity());
	}

	/** @param category danh mục của sản phẩm cùng danh mục cha (nếu có) */
	public static PublicProductDetailResponse toPublicDetail(ProductRow p, StockRow stock, List<ImageRow> images,
			Found category) {
		CategoryRow own = category.node().row();
		CategoryRow parent = category.parent();
		return new PublicProductDetailResponse(p.name(), p.slug(), p.description(), p.unit(), p.brand(), p.price(),
				stock.inStock(), images.stream().map(i -> ImageFiles.url(i.fileName())).toList(),
				new CategoryRef(own.name(), own.slug(), parent == null ? null
						: new ParentRef(parent.name(), parent.slug())));
	}

	public static ImageResponse toImage(ImageRow image) {
		return new ImageResponse(image.id(), ImageFiles.url(image.fileName()), image.sortOrder());
	}

	private static String coverUrl(List<ImageRow> images) {
		return images.isEmpty() ? null : ImageFiles.url(images.getFirst().fileName());
	}

	private static List<ImageResponse> toImages(List<ImageRow> images) {
		return images.stream().map(ProductMapper::toImage).toList();
	}

	private static StockResponse toStock(StockRow stock) {
		return new StockResponse(stock.quantity(), stock.version(), stock.updatedAt());
	}

}
