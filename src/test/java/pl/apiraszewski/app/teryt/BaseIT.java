package pl.apiraszewski.app.teryt;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;

/**
 * docker pull quay.io/testcontainers/ryuk:0.2.3 docker pull testcontainers/ryuk:0.3.3
 */
@Slf4j
@Transactional
@ActiveProfiles("testIT")
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = MOCK, classes = TerytApplication.class)
public abstract class BaseIT {

  @MockitoBean
  protected NominatimServiceInterface nominatimService;

  static final PostgreSQLContainer postgreSQLContainer;

  static {
    postgreSQLContainer = (PostgreSQLContainer) new PostgreSQLContainer(
        org.testcontainers.utility.DockerImageName.parse("postgis/postgis:16-3.4-alpine").asCompatibleSubstituteFor("postgres")
    )
        .withDatabaseName("test")
        .withUsername("test")
        .withPassword("test")
        .withReuse(true);
    postgreSQLContainer.start();
    log.info("--------------------------- postgreSQLContainer start with PostGIS");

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
