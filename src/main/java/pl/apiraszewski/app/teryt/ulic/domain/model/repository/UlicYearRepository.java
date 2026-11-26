package pl.apiraszewski.app.teryt.ulic.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicYearEntity;

import java.time.Year;
import java.util.List;

@Repository
public interface UlicYearRepository extends JpaRepository<UlicYearEntity, Year> {

    @Query("SELECT y.year FROM ulic_year y ORDER BY y.year ASC")
    List<Year> findAllYearsOrdered();
}
