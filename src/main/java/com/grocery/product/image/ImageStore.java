package com.grocery.product.image;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Nơi lưu tệp ảnh. Không gọi trong transaction: mỗi lần gọi là một lần qua mạng.
 * <p>
 * Kho lỗi hoặc không kết nối được → {@code BusinessException(PRODUCT_IMAGE_STORE_UNAVAILABLE)}.
 */
public interface ImageStore {

	void put(String fileName, byte[] content, String contentType);

	/** Rỗng nếu không có tệp. */
	Optional<byte[]> get(String fileName);

	/** Tệp không tồn tại cũng coi là xong. */
	void delete(String fileName);

	List<StoredFile> list();

	record StoredFile(String fileName, Instant lastModified) {
	}

}
