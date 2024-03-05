package pl.apiraszewski.app.teryt.terc.domain.model.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Optional;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "terc")
public class TercEntity {


    @EmbeddedId
    private TercEntityPK id;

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

    @Getter
    @NotNull
    @Size(min = 1, max = 200)
    @Column(name = "name")
    private String name;

    @NotNull
    @Size(min = 1, max = 100)
    @Column(name = "type")
    private String type;

    public TercDetails toTercDetails() {
        final Optional<TercLevel> oTercLevel = TercLevel.parseByName(type);
        if (oTercLevel.isEmpty()) {
            throw new IllegalStateException("Entity has unparsable TercLevel");
        }
        return new TercDetails(id.getCode(), name, oTercLevel.get());
    }
}
