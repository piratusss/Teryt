package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Checking of official sources for newer data.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "sync")
public class SyncProperties {

  /** Schedule of automatic checks; "-" turns them off. */
  @NotBlank
  private String cron = "-";
  /** Page of GUS with full register files; the files have no addresses of their own. */
  @NotBlank
  private String eterytUrl = "https://eteryt.stat.gov.pl/eTeryt/rejestr_teryt/udostepnianie_danych/baza_teryt/"
      + "uzytkownicy_indywidualni/pobieranie/pliki_pelne.aspx?contrast=default";
  @NotNull
  private Duration timeout = Duration.ofMinutes(2);
  /** Share of changed records above which an import needs a deliberate confirmation. */
  @DecimalMin("0.0")
  private double maxChangePercent = 5.0;
}
