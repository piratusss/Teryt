package pl.apiraszewski.app.teryt.verification.domain.model.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.verification.domain.model.HouseNumber;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The BuildingEntity class represents a building entity in the system.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "buildings")
public class BuildingEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @NotNull
  @Column(name = "teryt")
  @Size(min = 7, max = 7)
  private String teryt;

  @NotNull
  @Column(name = "house_no")
  @Size(min = 0, max = 20)
  private String houseNo;

  @NotNull
  @Column(name = "voivodeship")
  @Size(min = 2, max = 2)
  private String voivodeship;

  @NotNull
  @Column(name = "district")
  @Size(min = 2, max = 2)
  private String district;

  @NotNull
  @Column(name = "community")
  @Size(min = 2, max = 2)
  private String community;

  @NotNull
  @Column(name = "simc")
  @Size(min = 7, max = 7)
  private String simc;

  @NotNull
  @Column(name = "location")
  @Size(min = 0, max = 56)
  private String location;

  @Column(name = "ulic")
  @Size(min = 0, max = 5)
  private String ulic;

  @Column(name = "street")
  @Size(min = 0, max = 205)
  private String street;

  /** Identifier of the address in PRG (lokalnyId). */
  @NotNull
  @Column(name = "prg_id")
  private UUID prgId;

  /** House number in the form used for comparisons, see {@link HouseNumber#normalize}. */
  @NotNull
  @Column(name = "house_no_norm")
  @Size(max = 20)
  private String houseNoNorm;

  @Column(name = "post_code")
  @Size(max = 6)
  private String postCode;

  @Column(name = "version_date")
  private LocalDate versionDate;
}
