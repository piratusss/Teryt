package pl.apiraszewski.app.teryt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * docker pull quay.io/testcontainers/ryuk:0.2.3 docker pull testcontainers/ryuk:0.3.3
 */
@Slf4j
@Transactional
@ActiveProfiles("test")
public abstract class BaseIT {

  static final PostgreSQLContainer postgreSQLContainer;

  static {
    postgreSQLContainer = (PostgreSQLContainer) new PostgreSQLContainer("postgres:16.0")
        .withDatabaseName("test")
        .withUsername("test")
        .withPassword("test")
        .withReuse(true);
    postgreSQLContainer.start();
    log.info("--------------------------- postgreSQLContainer start");

  }

  //
  @DynamicPropertySource
  static void datasourceConfig(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgreSQLContainer::getJdbcUrl);
    registry.add("spring.datasource.password", postgreSQLContainer::getPassword);
    registry.add("spring.datasource.username", postgreSQLContainer::getUsername);
    log.info("--------------------------- postgreSQLContainer registry start");
  }
}
