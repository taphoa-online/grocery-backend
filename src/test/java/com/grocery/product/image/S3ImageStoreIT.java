package com.grocery.product.image;

import com.grocery.common.error.BusinessException;
import com.grocery.product.ProductErrorCode;
import com.grocery.product.image.ImageStore.StoredFile;
import com.grocery.support.ImageStoreContainerConfig;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** Kho ảnh trên container Silo thật. Mỗi test dùng một bucket riêng, chưa được tạo trước. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({ PostgresContainerConfig.class, ImageStoreContainerConfig.class })
class S3ImageStoreIT {

	@Autowired
	S3Client s3;

	@Autowired
	ImageStoreProperties properties;

	S3ImageStore store;

	@BeforeEach
	void setUp() {
		store = new S3ImageStore(s3, withBucket(properties, "test-" + UUID.randomUUID()));
	}

	static ImageStoreProperties withBucket(ImageStoreProperties p, String bucket) {
		return new ImageStoreProperties(p.endpoint(), p.region(), p.accessKey(), p.secretKey(), bucket);
	}

	@Test
	void createsConfiguredBucketOnStartup() {
		assertThat(s3.headBucket(r -> r.bucket(properties.bucket())).sdkHttpResponse().isSuccessful()).isTrue();
	}

	@Test
	void prepareCanRunTwice() {
		store.prepare();
		store.prepare();

		assertThat(store.list()).isEmpty();
	}

	@Test
	void storesAndReadsBackLargestAllowedFile() {
		byte[] content = new byte[5 * 1024 * 1024];
		new Random(1).nextBytes(content);

		store.put("a.png", content, "image/png"); // bucket chưa có → tự tạo

		assertThat(store.get("a.png")).hasValueSatisfying(b -> assertThat(b).isEqualTo(content));
		assertThat(store.list()).singleElement().satisfies(f -> {
			assertThat(f.fileName()).isEqualTo("a.png");
			assertThat(f.lastModified()).isCloseTo(Instant.now(), within(Duration.ofMinutes(5)));
		});
	}

	@Test
	void missingFileAndMissingBucketReadAsEmpty() {
		assertThat(store.get("khong-co.png")).isEmpty();
		store.prepare();
		assertThat(store.get("khong-co.png")).isEmpty();
	}

	@Test
	void deleteIsRepeatable() {
		store.put("a.png", new byte[] { 1 }, "image/png");

		store.delete("a.png");
		store.delete("a.png");

		assertThat(store.get("a.png")).isEmpty();
	}

	/** Kho trả tối đa 1.000 tệp mỗi lần: phải đi hết các trang. */
	@Test
	void listsMoreThanOnePage() {
		store.prepare();
		IntStream.range(0, 1_005).parallel().forEach(i -> store.put("f" + i, new byte[] { 1 }, "image/png"));

		assertThat(store.list()).extracting(StoredFile::fileName).doesNotHaveDuplicates().hasSize(1_005);
	}

	@Test
	void unreachableStoreBecomesBusinessErrorAndDoesNotStopStartup() {
		ImageStoreProperties down = new ImageStoreProperties(URI.create("http://127.0.0.1:1"), "us-east-1", "a", "b",
				"x");
		try (S3Client client = new ImageStoreConfig().imageStoreClient(down)) {
			S3ImageStore broken = new S3ImageStore(client, down);

			broken.prepare();
			assertThatThrownBy(() -> broken.put("a.png", new byte[] { 1 }, "image/png"))
				.isInstanceOfSatisfying(BusinessException.class,
						ex -> assertThat(ex.errorCode()).isEqualTo(ProductErrorCode.PRODUCT_IMAGE_STORE_UNAVAILABLE));
			assertThatThrownBy(() -> broken.get("a.png")).isInstanceOf(BusinessException.class);
		}
	}

}
