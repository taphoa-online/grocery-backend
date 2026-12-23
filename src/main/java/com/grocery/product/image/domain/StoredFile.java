package com.grocery.product.image.domain;

import java.time.Instant;

/** Một tệp đang nằm trong kho ảnh. */
public record StoredFile(String fileName, Instant lastModified) {
}
