package com.grocery.product.domain;

import com.grocery.category.domain.CategoryNode;
import com.grocery.category.domain.CategoryRow;
import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.ImageResponse;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductListItem;
import com.grocery.product.image.domain.ImageRow;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProductMapperTest {

	private static final Instant CREATED = Instant.parse("2026-12-23T08:00:00Z");

	private static final Instant UPDATED = Instant.parse("2026-12-23T09:00:00Z");

	private static final ProductRow COCA = new ProductRow(12L, 7L, "Coca-Cola lon", "coca-cola-lon", "Mô tả", "lon",
			"Coca-Cola", "SP000012", "8935049500000", 10_000, true, 3, CREATED, UPDATED);

	private static final ProductRow MINIMAL = new ProductRow(13L, 7L, "Muối", "muoi", null, "gói", null, "SP000013",
			null, 1, false, 0, CREATED, CREATED);

	/** Đã sắp đúng thứ tự hiển thị; ảnh id 9 đứng trước ảnh id 3. */
	private static final List<ImageRow> IMAGES = List.of(new ImageRow(9, 12, "b.png", 0), new ImageRow(3, 12, "a.jpg", 4));

	private static StockRow stock(int quantity) {
		return new StockRow(quantity, 5, UPDATED);
	}

	private static CategoryRow category(long id, Long parentId, String name, String slug) {
		return new CategoryRow(id, parentId, name, slug, null, true, 0, 0, CREATED, CREATED);
	}

	@Test
	void adminKeepsEveryField() {
		AdminProductResponse r = ProductMapper.toAdmin(COCA, stock(50), IMAGES, "Nước ngọt");

		assertThat(r.id()).isEqualTo(12);
		assertThat(r.categoryId()).isEqualTo(7);
		assertThat(r.categoryName()).isEqualTo("Nước ngọt");
		assertThat(r.name()).isEqualTo("Coca-Cola lon");
		assertThat(r.slug()).isEqualTo("coca-cola-lon");
		assertThat(r.description()).isEqualTo("Mô tả");
		assertThat(r.unit()).isEqualTo("lon");
		assertThat(r.brand()).isEqualTo("Coca-Cola");
		assertThat(r.sku()).isEqualTo("SP000012");
		assertThat(r.barcode()).isEqualTo("8935049500000");
		assertThat(r.price()).isEqualTo(10_000);
		assertThat(r.visible()).isTrue();
		assertThat(r.version()).isEqualTo(3);
		assertThat(r.stock().quantity()).isEqualTo(50);
		assertThat(r.stock().version()).isEqualTo(5);
		assertThat(r.stock().updatedAt()).isEqualTo(UPDATED);
		assertThat(r.createdAt()).isEqualTo(CREATED);
		assertThat(r.updatedAt()).isEqualTo(UPDATED);
	}

	@Test
	void adminItemMatchesDetailExceptDescription() {
		AdminProductListItem item = ProductMapper.toAdminItem(COCA, stock(50), IMAGES, "Nước ngọt");

		assertThat(item).usingRecursiveComparison().isEqualTo(ProductMapper.toAdmin(COCA, stock(50), IMAGES, "Nước ngọt"));
		assertThat(componentNames(AdminProductListItem.class)).doesNotContain("description");
	}

	@Test
	void optionalFieldsStayNull() {
		AdminProductResponse r = ProductMapper.toAdmin(MINIMAL, stock(0), IMAGES, "Gia vị");

		assertThat(r.description()).isNull();
		assertThat(r.brand()).isNull();
		assertThat(r.barcode()).isNull();
	}

	@Test
	void adminImagesKeepOrder() {
		assertThat(ProductMapper.toAdmin(COCA, stock(1), IMAGES, "Nước ngọt").images()).containsExactly(
				new ImageResponse(9, "/api/images/b.png", 0), new ImageResponse(3, "/api/images/a.jpg", 4));
		assertThat(ProductMapper.toAdmin(COCA, stock(1), List.of(), "Nước ngọt").images()).isEmpty();
	}

	@Test
	void firstImageIsTheCover() {
		assertThat(ProductMapper.toPublicItem(COCA, stock(1), IMAGES).imageUrl()).isEqualTo("/api/images/b.png");
		assertThat(ProductMapper.toPublicItem(COCA, stock(1), List.of()).imageUrl()).isNull();
	}

	@Test
	void publicDetailListsEveryImageUrl() {
		CategoryRow root = category(1, null, "Đồ uống", "do-uong");

		assertThat(ProductMapper
			.toPublicDetail(COCA, stock(1), IMAGES, new Found(new CategoryNode(root, List.of()), null))
			.images()).containsExactly("/api/images/b.png", "/api/images/a.jpg");
	}

	@Test
	void inStockFromOneUnit() {
		assertThat(ProductMapper.toPublicItem(COCA, stock(0), List.of()).inStock()).isFalse();
		assertThat(ProductMapper.toPublicItem(COCA, stock(1), List.of()).inStock()).isTrue();
	}

	@Test
	void publicDetailHasCategoryPath() {
		CategoryRow root = category(1, null, "Đồ uống", "do-uong");
		CategoryRow child = category(7, 1L, "Nước ngọt", "nuoc-ngot");

		PublicProductDetailResponse r = ProductMapper.toPublicDetail(COCA, stock(1), List.of(),
				new Found(new CategoryNode(child, List.of()), root));

		assertThat(r.category().slug()).isEqualTo("nuoc-ngot");
		assertThat(r.category().parent().slug()).isEqualTo("do-uong");
		assertThat(r.images()).isEmpty();
	}

	@Test
	void publicDetailInRootCategoryHasNoParent() {
		CategoryRow root = category(1, null, "Đồ uống", "do-uong");

		PublicProductDetailResponse r = ProductMapper.toPublicDetail(COCA, stock(0), List.of(),
				new Found(new CategoryNode(root, List.of()), null));

		assertThat(r.category().parent()).isNull();
		assertThat(r.inStock()).isFalse();
	}

	@Test
	void sellableNeedsBothProductAndCategoryVisible() {
		assertThat(ProductMapper.toSellable(COCA, stock(5), IMAGES, Set.of(7L))).isEqualTo(new SellableProduct(12,
				"coca-cola-lon", "Coca-Cola lon", "SP000012", "lon", "/api/images/b.png", 10_000, true, 5));
		assertThat(ProductMapper.toSellable(COCA, stock(5), IMAGES, Set.of(1L)).visible()).as("danh mục ẩn").isFalse();
		assertThat(ProductMapper.toSellable(COCA, stock(5), IMAGES, Set.of()).visible()).isFalse();
		assertThat(ProductMapper.toSellable(MINIMAL, stock(0), List.of(), Set.of(7L)))
			.isEqualTo(new SellableProduct(13, "muoi", "Muối", "SP000013", "gói", null, 1, false, 0));
	}

	/** Thêm trường mới vào DTO công khai phải là quyết định có chủ đích (FR-024). */
	@Test
	void publicResponsesExposeOnlyAgreedFields() {
		assertThat(componentNames(PublicProductListItem.class)).containsExactlyInAnyOrder("name", "slug", "unit",
				"brand", "price", "inStock", "imageUrl");
		assertThat(componentNames(PublicProductDetailResponse.class)).containsExactlyInAnyOrder("name", "slug",
				"description", "unit", "brand", "price", "inStock", "images", "category");
	}

	private static List<String> componentNames(Class<?> type) {
		return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
	}

}
