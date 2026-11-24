package pl.apiraszewski.app.teryt.ulic.domain.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The UlicEntity class represents a street entity.
 * It contains information about the code, voivodeship, district, community, category, type, and name of the street.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "ulic")
public class UlicEntity {

    @EmbeddedId
    private UlicEntityPK id;

    @NotNull
    @Size(min = 0, max = 7)
    @Column(name = "code")
    private String code;

    @NotNull
    @Size(min = 0, max = 2)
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

    @Size(min = 0, max = 5)
    @Column(name = "type")
    private String type;

    @Size(min = 0, max = 100)
    @Column(name = "name_1")
    private String name1;

    @Size(min = 0, max = 100)
    @Column(name = "name_2")
    private String name2;

    public UlicDetails toUlicDetails() {

        return new UlicDetails(code, id.getSym(), id.getSymUl(), type, name1, name2);
    }

}
