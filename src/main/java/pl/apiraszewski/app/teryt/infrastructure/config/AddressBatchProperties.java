package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Limits of address verification from CSV files.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "address-batch")
public class AddressBatchProperties {

  @Min(1)
  private int maxRows = 50_000;
  /** Results contain addresses from the uploaded file, so they are deleted after this time. */
  @NotNull
  private Duration resultTtl = Duration.ofHours(1);
}
