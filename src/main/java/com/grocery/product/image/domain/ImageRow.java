package com.grocery.product.image.domain;

/** Một dòng {@code product_image}. */
public record ImageRow(long id, long productId, String fileName, int sortOrder) {
}
