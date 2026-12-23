package com.grocery.category;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nhiều quản trị viên thao tác cùng lúc: các quy tắc kiểm-rồi-ghi vẫn đúng nhờ advisory lock (research.md R1,
 * SC-004). Gọi qua HTTP thật, các yêu cầu được thả cùng một thời điểm.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CategoryConcurrencyIT {

	static final String BASE = "/api/admin/categories";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	CategoryTestData data;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new CategoryTestData(jdbc);
		data.clear();
	}

	/** Thả mọi yêu cầu cùng lúc, chờ tất cả xong, trả kết quả theo đúng thứ tự truyền vào. */
	static List<Response> concurrently(List<Callable<Response>> calls) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(calls.size());
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<Response>> futures = new ArrayList<>();
			for (Callable<Response> call : calls) {
				futures.add(pool.submit(() -> {
					start.await();
					return call.call();
				}));
			}
			start.countDown();
			List<Response> out = new ArrayList<>();
			for (Future<Response> f : futures) {
				out.add(f.get(30, TimeUnit.SECONDS));
			}
			return out;
		}
		finally {
			pool.shutdownNow();
		}
	}

	Callable<Response> create(String name, Long parentId) {
		String body = "{\"name\":" + HttpApi.JSON.writeValueAsString(name) + ",\"parentId\":" + parentId + "}";
		return () -> api.post(BASE, body);
	}

	static long countStatus(List<Response> responses, int status) {
		return responses.stream().filter(r -> r.status() == status).count();
	}

	static void assertOtherCodes(List<Response> responses, int status, String code) {
		responses.stream()
			.filter(r -> r.status() != 201)
			.forEach(r -> r.assertProblem(status, code));
	}

	@Test
	void sameNameAtOnceCreatesExactlyOne() throws Exception {
		List<Callable<Response>> calls = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			calls.add(create(i % 2 == 0 ? "Đồ uống" : " đồ UỐNG ", null));
		}

		List<Response> results = concurrently(calls);

		assertThat(countStatus(results, 201)).isEqualTo(1);
		assertOtherCodes(results, 409, "CATEGORY_NAME_DUPLICATED");
		assertThat(data.count()).isEqualTo(1);
	}

	@Test
	void lastFreeSlotOfTotalLimitGoesToExactlyOne() throws Exception {
		data.seed(10, 48);
		for (int i = 1; i <= 9; i++) {
			data.insert("Them " + i, null, true, 100 + i);
		}
		assertThat(data.count()).isEqualTo(499);

		List<Callable<Response>> calls = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			calls.add(create("Mới " + i, null));
		}
		List<Response> results = concurrently(calls);

		assertThat(countStatus(results, 201)).isEqualTo(1);
		assertOtherCodes(results, 422, "CATEGORY_LIMIT_REACHED");
		assertThat(data.count()).isEqualTo(500);
	}

	@Test
	void lastFreeChildSlotGoesToExactlyOne() throws Exception {
		data.seed(1, 49);
		long root = 1L;

		List<Callable<Response>> calls = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			calls.add(create("Con mới " + i, root));
		}
		List<Response> results = concurrently(calls);

		assertThat(countStatus(results, 201)).isEqualTo(1);
		assertOtherCodes(results, 422, "CATEGORY_LIMIT_REACHED");
		assertThat(jdbc.queryForObject("select count(*) from category where parent_id = ?", Long.class, root))
			.isEqualTo(50);
	}

	@RepeatedTest(5)
	void deleteRootWhileCreatingChildNeverLeavesOrphan() throws Exception {
		long root = data.insert("Goc xoa", null, true, 0);

		List<Response> results = concurrently(List.of(() -> api.delete(BASE + "/" + root), create("Con", root)));
		Response delete = results.get(0);
		Response child = results.get(1);

		if (delete.status() == 204) {
			child.assertProblem(422, "CATEGORY_PARENT_NOT_FOUND");
		}
		else {
			delete.assertProblem(409, "CATEGORY_IN_USE");
			child.assertStatus(201);
		}
		assertThat(jdbc.queryForObject("""
				select count(*) from category c
				where c.parent_id is not null
				  and not exists (select 1 from category p where p.id = c.parent_id)
				""", Long.class)).isZero();
	}

	@Test
	void differentNamesWithSameSlugBaseGetDistinctSlugs() throws Exception {
		List<Response> results = concurrently(List.of(create("Rau củ", null), create("Rau-củ", null)));

		List<String> slugs = results.stream().map(r -> r.assertStatus(201).json().get("slug").asString()).toList();
		assertThat(slugs).containsExactlyInAnyOrder("rau-cu", "rau-cu-2");
	}

}
