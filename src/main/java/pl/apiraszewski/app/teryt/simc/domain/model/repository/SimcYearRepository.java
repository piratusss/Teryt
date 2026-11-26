package pl.apiraszewski.app.teryt.simc.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcYearEntity;

import java.time.Year;
import java.util.List;

@Repository
public interface SimcYearRepository extends JpaRepository<SimcYearEntity, Year> {

    @Query("SELECT y.year FROM simc_year y ORDER BY y.year ASC")
    List<Year> findAllYearsOrdered();
}
