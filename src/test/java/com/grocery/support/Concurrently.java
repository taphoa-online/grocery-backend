package com.grocery.support;

import com.grocery.support.HttpApi.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Gọi nhiều yêu cầu cùng một thời điểm trong integration test. */
public final class Concurrently {

	private Concurrently() {
	}

	/** Thả mọi yêu cầu cùng lúc, chờ tất cả xong (tối đa 30 giây), trả kết quả theo thứ tự truyền vào. */
	public static List<Response> run(List<Callable<Response>> calls) throws Exception {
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

}
