package com.grocery;

import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(PostgresContainerConfig.class)
class GroceryBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
