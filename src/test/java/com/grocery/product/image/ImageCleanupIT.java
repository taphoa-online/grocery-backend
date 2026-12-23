package com.grocery.product.image;

import com.grocery.product.ProductTestData;
import com.grocery.product.image.domain.ImageFiles;
import com.grocery.product.image.domain.ImageFiles.ImageType;
import com.grocery.product.image.domain.StoredFile;
import com.grocery.support.ImageStoreContainerConfig;
import com.grocery.support.MutableClock;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Dọn tệp ảnh thừa trên kho thật. Kho tự ghi giờ của tệp nên test tiến đồng hồ của ứng dụng. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({ PostgresContainerConfig.class, ImageStoreContainerConfig.class })
@ExtendWith(OutputCaptureExtension.class)
class ImageCleanupIT {

	@Autowired
	ImageCleanupJob job;

	@Autowired
	ImageStore store;

	@Autowired
	ProductImageService images;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	String used;

	@BeforeEach
	void setUp() {
		ProductTestData data = new ProductTestData(jdbc);
		data.clear();
		store.list().forEach(f -> store.delete(f.fileName()));
		long product = data.product("coca", data.category("do-uong", null, true), true, 1);
		images.add(product, TestImages.JPEG);
		used = store.list().getFirst().fileName();
	}

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	private String orphan() {
		String name = ImageFiles.fileName(UUID.randomUUID(), ImageType.PNG);
		store.put(name, TestImages.PNG, "image/png");
		return name;
	}

	@Test
	void deletesOldOrphansOnly() {
		orphan();

		job.cleanup();
		assertThat(store.list()).as("tệp mới chưa bị dọn").hasSize(2);

		clock.advance(Duration.ofHours(25));
		job.cleanup();
		job.cleanup();
		assertThat(store.list()).extracting(StoredFile::fileName).containsExactly(used);
	}

	@Test
	void tooManyOrphansStopTheJob(CapturedOutput output) {
		IntStream.range(0, 101).parallel().forEach(i -> orphan());
		clock.advance(Duration.ofHours(25));

		job.cleanup();

		assertThat(store.list()).hasSize(102);
		assertThat(output).contains("image.cleanup.blocked stored=102 orphans=101");
	}

}
