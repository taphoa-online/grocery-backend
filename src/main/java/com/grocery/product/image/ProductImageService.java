package com.grocery.product.image;

import com.grocery.product.dto.ImageResponse;
import com.grocery.product.dto.ReorderImagesRequest;
import com.grocery.product.image.domain.ImageFiles.ImageType;
import com.grocery.product.image.domain.ImageRow;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Hợp đồng nghiệp vụ ảnh sản phẩm. Cài đặt ở {@link ProductImageServiceImpl}. */
public interface ProductImageService {

	/** Thêm vào cuối. Loại ảnh nhận theo nội dung, không theo tên tệp hay {@code Content-Type} client gửi. */
	ImageResponse add(long productId, byte[] content);

	void reorder(long productId, ReorderImagesRequest req);

	void remove(long productId, long imageId);

	/** Nội dung ảnh cho khách; không tìm thấy → {@code NOT_FOUND}. */
	ImageContent open(String fileName);

	/** Ảnh theo id sản phẩm, đúng thứ tự hiển thị. Sản phẩm chưa có ảnh thì không có khoá. */
	Map<Long, List<ImageRow>> imagesOf(Collection<Long> productIds);

	/**
	 * Gọi trong transaction xoá sản phẩm, trước khi xoá: khoá sản phẩm để không ai thêm ảnh nữa, trả tên các tệp cần
	 * {@link #deleteFiles} sau khi commit.
	 */
	List<String> lockFilesOf(long productId);

	/** Xoá tệp, gọi ngoài transaction. Kho lỗi chỉ ghi log: tệp thừa không hiện ở đâu. */
	void deleteFiles(List<String> fileNames);

	record ImageContent(ImageType type, byte[] bytes) {
	}

}
