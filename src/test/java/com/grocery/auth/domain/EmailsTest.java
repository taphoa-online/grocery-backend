package com.grocery.auth.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class EmailsTest {

	// ------------------------------------------------------------------ P1 normalize

	@Nested
	class Normalize {

		@Test
		void trimsAndLowercases() {
			assertThat(Emails.normalize(" Admin@TapHoa.VN ")).isEqualTo("admin@taphoa.vn");
		}

		@Test
		void trimsNonBreakingSpaceAndTab() {
			assertThat(Emails.normalize("\u00A0a@b.vn\t")).isEqualTo("a@b.vn");
			assertThat(Emails.normalize("\n\u2007A@B.VN\u202F")).isEqualTo("a@b.vn");
		}

		@Test
		void nullStaysNull() {
			assertThat(Emails.normalize(null)).isNull();
		}

		@ParameterizedTest
		@ValueSource(strings = { "", "   ", "\u00A0\t" })
		void blankBecomesEmpty(String raw) {
			assertThat(Emails.normalize(raw)).isEmpty();
		}

		@Test
		void keepsInnerWhitespaceSoValidationRejectsIt() {
			assertThat(Emails.normalize("a b@c.vn")).isEqualTo("a b@c.vn");
		}

		@Test
		void doesNotDependOnDefaultLocale() {
			Locale original = Locale.getDefault();
			try {
				Locale.setDefault(Locale.forLanguageTag("tr"));
				assertThat(Emails.normalize("ADMIN@X.VN")).isEqualTo("admin@x.vn");
			}
			finally {
				Locale.setDefault(original);
			}
		}

		@Test
		void alreadyNormalizedIsUnchanged() {
			assertThat(Emails.normalize("a@b.vn")).isEqualTo("a@b.vn");
		}

	}

	// ------------------------------------------------------------------ P2 mask

	@Nested
	class Mask {

		@Test
		void keepsFirstCharAndDomain() {
			assertThat(Emails.mask("admin@taphoa.vn")).isEqualTo("a***@taphoa.vn");
			assertThat(Emails.mask("ab@x.vn")).isEqualTo("a***@x.vn");
		}

		@Test
		void singleCharLocalPartIsFullyHidden() {
			assertThat(Emails.mask("a@x.vn")).isEqualTo("*@x.vn");
		}

		@Test
		void emptyLocalPart() {
			assertThat(Emails.mask("@x.vn")).isEqualTo("***@x.vn");
		}

		@Test
		void usesLastAt() {
			assertThat(Emails.mask("a@b@x.vn")).isEqualTo("a***@x.vn");
		}

		@Test
		void invalidInputsAreFullyHidden() {
			assertThat(Emails.mask(null)).isEqualTo("***");
			assertThat(Emails.mask("")).isEqualTo("***");
			assertThat(Emails.mask("khong-co-a-cong")).isEqualTo("***");
		}

	}

}
