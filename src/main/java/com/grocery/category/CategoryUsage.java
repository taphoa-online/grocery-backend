package com.grocery.category;

/**
 * Danh mục đang được tính năng khác dùng hay không — để chặn xoá (FR-015 của 002). Tính năng sản phẩm cài đặt
 * interface này nên package danh mục không phụ thuộc vào package sản phẩm.
 */
public interface CategoryUsage {

	/** Số sản phẩm gắn trực tiếp vào danh mục, gồm cả sản phẩm ẩn. */
	long countProducts(long categoryId);

}
