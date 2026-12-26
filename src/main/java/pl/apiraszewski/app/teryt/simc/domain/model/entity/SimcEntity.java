package pl.apiraszewski.app.teryt.simc.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.common.model.TemporalRecord;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;

import java.time.Year;
import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "simc")
@Table(name = "simc")
public class SimcEntity implements TemporalRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @NotNull
  @Size(min = 1, max = 7)
  @Column(name = "symbol")
  private String symbol;

  @NotNull
  @Size(min = 1, max = 100)
  @Column(name = "symbol_pod")
  private String symbolPod;

  @NotNull
  @Column(name = "year_from")
  private Year yearFrom;

  @Column(name = "year_to")
  private Year yearTo;

  @NotNull
  @Size(min = 2, max = 7)
  @Column(name = "code")
  private String code;

  @NotNull
  @Size(min = 1, max = 2)
  @Column(name = "voivodeship")
  private String voivodeship;

  @Size(min = 0, max = 2)
  @Column(name = "district")
  private String district;

  @Size(min = 0, max = 2)
  @Column(name = "community")
  private String community;

  @Column(name = "category")
  private Character category;

  @Size(min = 0, max = 2)
  @Column(name = "rm")
  private String rm;

  @Column(name = "mz")
  private Character mz;

  @NotNull
  @Size(min = 1, max = 200)
  @Column(name = "name")
  private String name;

  public SimcDetails toSimcDetails() {
    return SimcDetails.builder()
        .code(code)
        .symbol(symbol)
        .symbolPod(symbolPod)
        .name(name)
        .rm(rm)
        .build();
  }

  public boolean isValidInYear(Year year) {
    boolean afterOrEqualStart = !yearFrom.isAfter(year);
    boolean beforeOrEqualEnd = yearTo == null || !yearTo.isBefore(year);
    return afterOrEqualStart && beforeOrEqualEnd;
  }
}
