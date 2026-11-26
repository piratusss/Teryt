package pl.apiraszewski.app.teryt.ulic.domain.model.entity;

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
@Entity(name = "ulic_year")
@Table(name = "ulic_year")
public class UlicYearEntity {

    @Id
    @Column(name = "year")
    private Year year;

    @Column(name = "imported_at")
    private LocalDateTime importedAt;

    public UlicYearEntity(Year year) {
        this.year = year;
        this.importedAt = LocalDateTime.now();
    }
}
