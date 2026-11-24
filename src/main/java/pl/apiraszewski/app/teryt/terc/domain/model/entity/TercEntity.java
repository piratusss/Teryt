package pl.apiraszewski.app.teryt.terc.domain.model.entity;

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
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "terc")
@Table(name = "terc")
public class TercEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @Column(name = "code")
    private TercCode code;

    @NotNull
    @Column(name = "year_from")
    private Year yearFrom;

    @Column(name = "year_to")
    private Year yearTo;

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
        return new TercDetails(code, name, oTercLevel.get());
    }

    public boolean isValidInYear(Year year) {
        boolean afterOrEqualStart = !yearFrom.isAfter(year);
        boolean beforeOrEqualEnd = yearTo == null || !yearTo.isBefore(year);
        return afterOrEqualStart && beforeOrEqualEnd;
    }
}
