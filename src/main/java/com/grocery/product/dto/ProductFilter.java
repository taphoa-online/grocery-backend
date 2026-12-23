package com.grocery.product.dto;

/**
 * Điều kiện lọc danh sách quản trị; trường {@code null} = không lọc.
 *
 * @param categoryId danh mục gốc gồm cả các con
 * @param keyword    tìm theo tên, SKU, mã vạch
 */
public record ProductFilter(Long categoryId, Boolean visible, String keyword) {
}
