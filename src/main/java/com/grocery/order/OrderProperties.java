package com.grocery.order;

import com.grocery.order.domain.BankAccount;
import com.grocery.order.domain.ShippingPolicy;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Cấu hình đặt hàng {@code grocery.order.*}. Phí giao thiếu hoặc âm → ứng dụng không khởi động.
 *
 * @param freeShippingFrom tiền hàng từ mức này thì miễn phí giao; để trống = không bao giờ miễn phí
 * @param bank             tài khoản nhận chuyển khoản; thiếu hoặc sai trường nào thì khách chỉ thấy COD
 */
@ConfigurationProperties("grocery.order")
record OrderProperties(Long shippingFee, Long freeShippingFrom, Bank bank) {

	record Bank(String bin, String name, String accountNumber, String accountHolder) {
	}

	OrderProperties {
		if (shippingFee == null) {
			throw new IllegalArgumentException("Thiếu phí giao (ORDER_SHIPPING_FEE)");
		}
		bank = bank == null ? new Bank(null, null, null, null) : bank;
	}

	ShippingPolicy shippingPolicy() {
		return new ShippingPolicy(shippingFee, freeShippingFrom);
	}

	Optional<BankAccount> bankAccount() {
		return BankAccount.of(bank.bin(), bank.name(), bank.accountNumber(), bank.accountHolder());
	}

	/** Có điền nhưng không dùng được: gần như chắc chắn là gõ sai. */
	boolean bankMisconfigured() {
		return bankAccount().isEmpty() && Stream.of(bank.bin(), bank.name(), bank.accountNumber(), bank.accountHolder())
			.anyMatch(v -> v != null && !v.isBlank());
	}

}
