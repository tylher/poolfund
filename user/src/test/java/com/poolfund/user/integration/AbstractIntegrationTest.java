package com.poolfund.user.integration;

import com.poolfund.user.support.TestContainerConfig;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "jwt.secret=" + AbstractIntegrationTest.JWT_SECRET,
        "jwt.exp=3600000"
})
@Import(TestContainerConfig.class)
public class AbstractIntegrationTest {
  public static final String JWT_SECRET = "integration-test-secret-integration-test-0123456789";


}
