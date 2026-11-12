package com.poolfund.user;

import com.poolfund.user.support.TestContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = {
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"jwt.secret=integration-test-secret-integration-test-0123456789",
		"jwt.expiration-ms=3600000"
})
@Import(TestContainerConfig.class)
class UserApplicationTests {

	@Test
	void contextLoads() {
	}

}
