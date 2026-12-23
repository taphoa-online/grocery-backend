package com.grocery.auth.domain;

import com.grocery.auth.domain.BootstrapDecision.BootstrapConfig;
import com.grocery.auth.domain.BootstrapDecision.Create;
import com.grocery.auth.domain.BootstrapDecision.InvalidReason;
import com.grocery.auth.domain.BootstrapDecision.SkipExists;
import com.grocery.auth.domain.BootstrapDecision.SkipInvalid;
import com.grocery.auth.domain.BootstrapDecision.SkipMissing;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BootstrapDecisionTest {

	static final BootstrapConfig OK = new BootstrapConfig(" Admin@TapHoa.VN ", "  Chủ tiệm ", "mat-khau-ban-dau");

	@Test
	void createsWhenNoAdminAndConfigValid() {
		assertThat(BootstrapDecision.decide(0, OK))
			.isEqualTo(new Create("admin@taphoa.vn", "Chủ tiệm", "mat-khau-ban-dau"));
	}

	@Test
	void passwordIsNotTrimmed() {
		BootstrapConfig cfg = new BootstrapConfig("a@b.vn", "A", " mat-khau ");
		assertThat(BootstrapDecision.decide(0, cfg)).isEqualTo(new Create("a@b.vn", "A", " mat-khau "));
	}

	@Test
	void skipsWhenAdminExistsAndReportsLeftoverPassword() {
		assertThat(BootstrapDecision.decide(1, OK)).isEqualTo(new SkipExists(true));
		assertThat(BootstrapDecision.decide(3, new BootstrapConfig("a@b.vn", "A", null))).isEqualTo(new SkipExists(false));
		assertThat(BootstrapDecision.decide(1, new BootstrapConfig(null, null, "  "))).isEqualTo(new SkipExists(false));
	}

	@Test
	void existingAdminSkipsConfigValidation() {
		assertThat(BootstrapDecision.decide(1, new BootstrapConfig("khong-hop-le", "", "1"))).isEqualTo(new SkipExists(true));
	}

	@Test
	void listsEveryMissingVariable() {
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig(null, "  ", "")))
			.isEqualTo(new SkipMissing(List.of("ADMIN_BOOTSTRAP_EMAIL", "ADMIN_BOOTSTRAP_NAME", "ADMIN_BOOTSTRAP_PASSWORD")));
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig("a@b.vn", "A", "   ")))
			.isEqualTo(new SkipMissing(List.of("ADMIN_BOOTSTRAP_PASSWORD")));
		assertThat(BootstrapDecision.decide(0, null))
			.isEqualTo(new SkipMissing(List.of("ADMIN_BOOTSTRAP_EMAIL", "ADMIN_BOOTSTRAP_NAME", "ADMIN_BOOTSTRAP_PASSWORD")));
	}

	@Test
	void invalidEmail() {
		for (String email : new String[] { "khong-co-a-cong", "a@b", "a b@c.vn", "a@@b.vn" }) {
			assertThat(BootstrapDecision.decide(0, new BootstrapConfig(email, "A", "mat-khau-ban-dau")))
				.as(email)
				.isEqualTo(new SkipInvalid(InvalidReason.EMAIL_INVALID));
		}
	}

	@Test
	void emailTooLong() {
		String email = "a".repeat(250) + "@b.vn";
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig(email, "A", "mat-khau-ban-dau")))
			.isEqualTo(new SkipInvalid(InvalidReason.EMAIL_TOO_LONG));
	}

	@Test
	void passwordViolations() {
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig("a@b.vn", "A", "1234567")))
			.isEqualTo(new SkipInvalid(InvalidReason.PASSWORD_TOO_SHORT));
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig("a@b.vn", "A", "x".repeat(129))))
			.isEqualTo(new SkipInvalid(InvalidReason.PASSWORD_TOO_LONG));
	}

	@Test
	void nameLimit() {
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig("a@b.vn", "n".repeat(100), "mat-khau-ban-dau")))
			.isInstanceOf(Create.class);
		assertThat(BootstrapDecision.decide(0, new BootstrapConfig("a@b.vn", "n".repeat(101), "mat-khau-ban-dau")))
			.isEqualTo(new SkipInvalid(InvalidReason.NAME_TOO_LONG));
	}

}
