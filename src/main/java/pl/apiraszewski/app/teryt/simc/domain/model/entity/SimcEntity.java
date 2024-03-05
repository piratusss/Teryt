package pl.apiraszewski.app.teryt.simc.domain.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse;
import pl.apiraszewski.app.teryt.simc.domain.enums.SimcLevel;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "simc")
@Table(name = "simc")
public class SimcEntity {

  @EmbeddedId
  private SimcEntityPK id;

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

  @Getter
  @NotNull
  @Size(min = 1, max = 200)
  @Column(name = "name")
  private String name;

  public SimcDetails toSimcDetails() {

    return SimcDetails.builder().code(code).symbol(id.getSymbol()).symbolPod(id.getSymbol_pod()).name(name).rm(rm).build();

  }

}
