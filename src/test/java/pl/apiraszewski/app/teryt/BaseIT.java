package pl.apiraszewski.app.teryt;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;

import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.DockerImageName;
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

  static final PostgreSQLContainer<?> postgreSQLContainer;

  static {
    postgreSQLContainer = new PostgreSQLContainer<>(buildPostgresImage())
        .withDatabaseName("test")
        .withUsername("test")
        .withPassword("test")
        .withReuse(true);
    postgreSQLContainer.start();
    log.info("--------------------------- postgreSQLContainer start with PostGIS and pgvector");
  }

  private static DockerImageName buildPostgresImage() {
    try {
      String imageName = new ImageFromDockerfile("teryt-postgis-pgvector-test", false)
          .withDockerfile(Path.of("db/Dockerfile"))
          .get();
      return DockerImageName.parse(imageName).asCompatibleSubstituteFor("postgres");
    } catch (Exception e) {
      throw new IllegalStateException(
          "Failed to build PostgreSQL PostGIS + pgvector test image from db/Dockerfile", e);
    }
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
