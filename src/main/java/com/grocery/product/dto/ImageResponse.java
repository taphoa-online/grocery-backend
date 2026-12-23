package com.grocery.product.dto;

/** Một ảnh sản phẩm cho CMS. {@code url} là đường dẫn tương đối với gốc của API. */
public record ImageResponse(long id, String url, int sortOrder) {
}
