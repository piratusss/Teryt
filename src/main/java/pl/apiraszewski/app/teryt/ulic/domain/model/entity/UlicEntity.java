package pl.apiraszewski.app.teryt.ulic.domain.model.entity;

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
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import java.time.Year;
import java.util.UUID;

/**
 * The UlicEntity class represents a street entity with temporal validity (yearFrom, yearTo).
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "ulic")
@Table(name = "ulic")
public class UlicEntity implements TemporalRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @Size(min = 1, max = 7)
    @Column(name = "sym")
    private String sym;

    @NotNull
    @Size(min = 1, max = 7)
    @Column(name = "sym_ul")
    private String symUl;

    @NotNull
    @Column(name = "year_from")
    private Year yearFrom;

    @Column(name = "year_to")
    private Year yearTo;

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
        return new UlicDetails(code, sym, symUl, type, name1, name2);
    }

    public boolean isValidInYear(Year year) {
        boolean afterOrEqualStart = !yearFrom.isAfter(year);
        boolean beforeOrEqualEnd = yearTo == null || !yearTo.isBefore(year);
        return afterOrEqualStart && beforeOrEqualEnd;
    }
}
