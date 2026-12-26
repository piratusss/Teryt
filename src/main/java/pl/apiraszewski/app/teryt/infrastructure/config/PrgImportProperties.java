package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

/**
 * Location of PRG archives on the server. They are too large to upload, so the admin copies them to this directory.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "prg.import")
public class PrgImportProperties {

  @NotNull
  private Path directory = Path.of("data");
}
