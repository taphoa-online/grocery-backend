package com.grocery.order;

import com.grocery.order.OrderProperties.Bank;
import com.grocery.order.domain.BankAccount;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderPropertiesTest {

	private static OrderProperties withBank(Bank bank) {
		return new OrderProperties(20_000L, null, bank);
	}

	@Test
	void fullBankAccountIsUsed() {
		OrderProperties p = withBank(new Bank("970416", "ACB", "257678859", "NGUYEN VAN A"));

		assertThat(p.bankAccount()).contains(new BankAccount("970416", "ACB", "257678859", "NGUYEN VAN A"));
		assertThat(p.bankMisconfigured()).isFalse();
	}

	@Test
	void noBankAccountIsAValidChoice() {
		assertThat(withBank(null).bankAccount()).isEmpty();
		assertThat(withBank(null).bankMisconfigured()).isFalse();
		assertThat(withBank(new Bank("", "", " ", "")).bankMisconfigured()).isFalse();
	}

	@Test
	void halfFilledBankAccountIsReported() {
		OrderProperties p = withBank(new Bank("970416", "ACB", "", "NGUYEN VAN A"));

		assertThat(p.bankAccount()).isEmpty();
		assertThat(p.bankMisconfigured()).isTrue();
	}

	@Test
	void shippingFeeIsRequired() {
		assertThatThrownBy(() -> new OrderProperties(null, 1L, null)).hasMessageContaining("ORDER_SHIPPING_FEE");
		assertThat(withBank(null).shippingPolicy().feeOf(1_000_000)).isEqualTo(20_000);
	}

}
