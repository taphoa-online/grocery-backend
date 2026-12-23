package com.grocery.auth.domain;

import com.grocery.auth.domain.AdminMapper.AccountView;
import com.grocery.auth.domain.AdminMapper.AdminMe;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class AdminMapperTest {

	@Test
	void mapsOnlyPublicFields() {
		AccountView account = new AccountView(7L, "admin@taphoa.vn", "Chủ tiệm", AdminRole.ADMIN, AccountStatus.ACTIVE);

		assertThat(AdminMapper.toMe(account)).isEqualTo(new AdminMe("admin@taphoa.vn", "Chủ tiệm", "ADMIN"));
	}

	@Test
	void adminMeHasNoInternalFields() {
		assertThat(Arrays.stream(AdminMe.class.getRecordComponents()).map(RecordComponent::getName))
			.containsExactly("email", "displayName", "role");
	}

	@Test
	void nullAccountGivesNull() {
		assertThat(AdminMapper.toMe(null)).isNull();
	}

}
