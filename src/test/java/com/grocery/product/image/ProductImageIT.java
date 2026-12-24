package com.grocery.product.image;

import com.grocery.product.ProductTestData;
import com.grocery.support.Concurrently;
import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.ImageStoreContainerConfig;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Quản lý và xem ảnh sản phẩm qua HTTP thật, kho ảnh thật (US4). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({ PostgresContainerConfig.class, ImageStoreContainerConfig.class })
class ProductImageIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ImageStore store;

	HttpApi api;

	HttpApi customer;

	ProductTestData data;

	long category;

	long coca;

	@BeforeEach
	void setUp() {
		String port = env.getProperty("local.server.port");
		api = new HttpApi(port).loginAsAdmin();
		customer = new HttpApi(port);
		data = new ProductTestData(jdbc);
		data.clear();
		store.list().forEach(f -> store.delete(f.fileName()));
		category = data.category("do-uong", null, true);
		coca = data.product("coca", category, true, 1);
	}

	static String path(long productId) {
		return "/api/admin/products/" + productId + "/images";
	}

	Response upload(long productId, byte[] content) {
		return api.upload(path(productId), "file", "anh.jpg", "image/jpeg", content);
	}

	long add(byte[] content) {
		return upload(coca, content).assertStatus(201).json().get("id").asLong();
	}

	Response reorder(Object ids) {
		return api.put(path(coca) + "/order", "{\"orderedIds\":" + ids + "}");
	}

	/** Id ảnh theo đúng thứ tự CMS nhận được. */
	List<Long> imageIds() {
		List<Long> ids = new ArrayList<>();
		api.get("/api/admin/products/" + coca).json().get("images").forEach(n -> ids.add(n.get("id").asLong()));
		return ids;
	}

	List<String> publicImages() {
		List<String> urls = new ArrayList<>();
		customer.get("/api/products/coca").json().get("images").forEach(n -> urls.add(n.asString()));
		return urls;
	}

	String cover() {
		JsonNode url = customer.get("/api/categories/do-uong/products").json().get("items").get(0).get("imageUrl");
		return url.isNull() ? null : url.asString();
	}

	// ---------------------------------------------------------------- thêm và xem

	@Test
	void firstImageBecomesCoverAndCustomersCanOpenIt() {
		assertThat(cover()).isNull();

		Response r = upload(coca, TestImages.JPEG).assertStatus(201);

		String url = r.json().get("url").asString();
		assertThat(url).matches("/api/images/[0-9a-f-]{36}\\.jpg");
		assertThat(r.raw().headers().firstValue("Location")).contains(url);
		assertThat(r.json().get("sortOrder").asInt()).isZero();
		assertThat(cover()).isEqualTo(url);
		assertThat(publicImages()).containsExactly(url);
		assertThat(api.get("/api/admin/products").json().get("items").get(0).get("images").get(0)).isEqualTo(r.json());

		HttpResponse<byte[]> image = customer.download(url);
		assertThat(image.statusCode()).isEqualTo(200);
		assertThat(image.body()).isEqualTo(TestImages.JPEG);
		assertThat(image.headers().firstValue("Content-Type")).contains("image/jpeg");
		assertThat(image.headers().allValues("Cache-Control")).singleElement()
			.satisfies(v -> assertThat(v).contains("max-age=31536000", "public", "immutable"));
		assertThat(image.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
	}

	@Test
	void typeComesFromContentNotFromName() {
		String png = upload(coca, TestImages.PNG).assertStatus(201).json().get("url").asString();
		String webp = upload(coca, TestImages.WEBP).assertStatus(201).json().get("url").asString();

		assertThat(png).endsWith(".png");
		assertThat(customer.download(png).headers().firstValue("Content-Type")).contains("image/png");
		assertThat(customer.download(webp).headers().firstValue("Content-Type")).contains("image/webp");
	}

	@Test
	void privateMetadataIsRemovedBeforeStoring() {
		List<byte[]> uploads = List.of(PrivateImages.jpeg(6), PrivateImages.png(6),
				PrivateImages.webp(PrivateImages.WEBP_ALPHA, 6));

		for (byte[] original : uploads) {
			Response r = upload(coca, original).assertStatus(201);
			byte[] served = customer.download(r.json().get("url").asString()).body();

			assertThat(PrivateImages.latin1(original)).contains(PrivateImages.SECRET);
			assertThat(PrivateImages.latin1(served)).doesNotContain(PrivateImages.SECRET)
				.as("hướng xoay 6 còn nguyên")
				.contains("\u0001\u0012\0\3\0\0\0\1\0\6");
			assertThat(jdbc.queryForObject("select size_bytes from product_image where id = ?", Integer.class,
					r.json().get("id").asLong()))
				.isEqualTo(served.length);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "gia-mao.jpg", "<svg onload=alert(1)>", "GIF89a", "",
			"\u0089PNG\r\n\u001A\n", "\u00FF\u00D8\u00FF", "RIFF....WEBP" })
	void fakeImagesAreRejected(String content) {
		long existing = add(TestImages.JPEG);

		upload(coca, content.getBytes(StandardCharsets.ISO_8859_1)).assertProblem(422, "PRODUCT_IMAGE_INVALID");
		assertThat(imageIds()).containsExactly(existing);
		assertThat(store.list()).hasSize(1);
	}

	@Test
	void fiveMegabytesIsTheLimit() {
		upload(coca, TestImages.jpegOf(5 * 1024 * 1024)).assertStatus(201);

		upload(coca, TestImages.jpegOf(5 * 1024 * 1024 + 1)).assertProblem(413, "PAYLOAD_TOO_LARGE");
		upload(coca, TestImages.jpegOf(8 * 1024 * 1024)).assertProblem(413, "PAYLOAD_TOO_LARGE");
		assertThat(imageIds()).hasSize(1);
	}

	@Test
	void ninthImageIsRejected() {
		for (int i = 0; i < 8; i++) {
			add(TestImages.JPEG);
		}

		Response r = upload(coca, TestImages.JPEG).assertProblem(422, "PRODUCT_IMAGE_LIMIT_REACHED");
		assertThat(r.json().get("detail").asString()).isEqualTo("Mỗi sản phẩm có tối đa 8 ảnh");
		assertThat(store.list()).hasSize(8);
	}

	@Test
	void simultaneousUploadsNeverExceedTheLimit() throws Exception {
		for (int i = 0; i < 7; i++) {
			add(TestImages.JPEG);
		}

		List<Response> responses = Concurrently.run(List.of(() -> upload(coca, TestImages.PNG),
				() -> upload(coca, TestImages.PNG), () -> upload(coca, TestImages.PNG)));

		assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
		responses.stream()
			.filter(r -> r.status() != 201)
			.forEach(r -> r.assertProblem(422, "PRODUCT_IMAGE_LIMIT_REACHED"));
		assertThat(imageIds()).hasSize(8);
		assertThat(store.list()).as("tệp của lượt thua phải được dọn").hasSize(8);
	}

	@Test
	void malformedUploads() {
		upload(999, TestImages.JPEG).assertProblem(404, "PRODUCT_NOT_FOUND");
		assertThat(api.upload(path(coca), "sai-ten", "a.jpg", "image/jpeg", TestImages.JPEG)
			.assertProblem(400, "VALIDATION_FAILED")
			.errorFields()).containsExactly("file");
		api.post(path(coca), "{}").assertProblem(415, "UNSUPPORTED_MEDIA_TYPE");
		api.send("POST", path(coca), "x", Map.of("Content-Type", "multipart/form-data"))
			.assertProblem(400, "MALFORMED_REQUEST");
		assertThat(store.list()).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "khong-co.jpg", "00000000-0000-0000-0000-000000000000.jpg", "..%2Fsecret" })
	void unknownFileIsNotFoundEvenWhenOnlyImagesAreAccepted(String name) {
		HttpResponse<byte[]> r = customer.download("/api/images/" + name);

		assertThat(r.statusCode()).isBetween(400, 404);
		assertThat(r.headers().firstValue("Cache-Control").orElse("")).doesNotContain("immutable");
	}

	// ---------------------------------------------------------------- sắp xếp và gỡ

	@Test
	void reorderChangesCoverAndPublicOrder() {
		long a = add(TestImages.JPEG);
		long b = add(TestImages.PNG);
		long c = add(TestImages.WEBP);

		reorder(List.of(c, a, b)).assertStatus(204);

		assertThat(imageIds()).containsExactly(c, a, b);
		assertThat(cover()).endsWith(".webp");
		assertThat(publicImages()).satisfiesExactly(u -> assertThat(u).endsWith(".webp"),
				u -> assertThat(u).endsWith(".jpg"), u -> assertThat(u).endsWith(".png"));
	}

	@Test
	void invalidOrderChangesNothing() {
		long a = add(TestImages.JPEG);
		long b = add(TestImages.PNG);

		for (List<Long> ids : List.of(List.of(a), List.of(a, a), List.of(a, b, 999L), List.<Long>of())) {
			reorder(ids).assertProblem(422, "PRODUCT_IMAGE_ORDER_INVALID");
		}
		assertThat(reorder(null).assertProblem(400, "VALIDATION_FAILED").errorFields()).containsExactly("orderedIds");
		api.put(path(999) + "/order", "{\"orderedIds\":[]}").assertProblem(404, "PRODUCT_NOT_FOUND");
		assertThat(imageIds()).containsExactly(a, b);
	}

	@Test
	void removingCoverPromotesNextAndDeletesFile() {
		long a = add(TestImages.JPEG);
		long b = add(TestImages.PNG);
		String removedUrl = cover();

		api.delete(path(coca) + "/" + a).assertStatus(204);

		assertThat(imageIds()).containsExactly(b);
		assertThat(cover()).endsWith(".png");
		assertThat(customer.download(removedUrl).statusCode()).isEqualTo(404);
		assertThat(store.list()).hasSize(1);
		api.delete(path(coca) + "/" + a).assertProblem(404, "PRODUCT_IMAGE_NOT_FOUND");
		assertThat(add(TestImages.WEBP)).isPositive();
		assertThat(imageIds()).startsWith(b).hasSize(2);
	}

	@Test
	void imageOfAnotherProductIsNotReachable() {
		long image = add(TestImages.JPEG);
		long pepsi = data.product("pepsi", category, true, 1);

		api.delete(path(pepsi) + "/" + image).assertProblem(404, "PRODUCT_IMAGE_NOT_FOUND");
		api.delete(path(999) + "/" + image).assertProblem(404, "PRODUCT_NOT_FOUND");
		assertThat(imageIds()).containsExactly(image);
	}

	@Test
	void deletingProductDeletesItsFiles() {
		add(TestImages.JPEG);
		add(TestImages.PNG);

		api.delete("/api/admin/products/" + coca).assertStatus(204);

		assertThat(jdbc.queryForObject("select count(*) from product_image", Long.class)).isZero();
		assertThat(store.list()).isEmpty();
	}

	@Test
	void anonymousCannotManageImages() {
		long image = add(TestImages.JPEG);

		customer.upload(path(coca), "file", "a.jpg", "image/jpeg", TestImages.JPEG).assertProblem(401, "AUTH_REQUIRED");
		customer.put(path(coca) + "/order", "{\"orderedIds\":[]}").assertProblem(401, "AUTH_REQUIRED");
		customer.delete(path(coca) + "/" + image).assertProblem(401, "AUTH_REQUIRED");
		assertThat(imageIds()).containsExactly(image);
	}

}
