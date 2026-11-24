package pl.apiraszewski.app.teryt.terc.domain.model.entity;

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
@Entity(name = "terc_year")
@Table(name = "terc_year")
public class TercYearEntity {

    @Id
    @Column(name = "year")
    private Year year;

    @Column(name = "imported_at")
    private LocalDateTime importedAt;

    public TercYearEntity(Year year) {
        this.year = year;
        this.importedAt = LocalDateTime.now();
    }
}
