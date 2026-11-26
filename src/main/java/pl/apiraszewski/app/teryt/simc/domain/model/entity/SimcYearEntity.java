package pl.apiraszewski.app.teryt.simc.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.Year;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "simc_year")
@Table(name = "simc_year")
public class SimcYearEntity {

    @Id
    @Column(name = "year")
    private Year year;

    @Column(name = "imported_at")
    private LocalDateTime importedAt;

    public SimcYearEntity(Year year) {
        this.year = year;
        this.importedAt = LocalDateTime.now();
    }
}
