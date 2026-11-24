package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercYearEntity;

import java.time.Year;
import java.util.List;

@Repository
public interface TercYearRepository extends JpaRepository<TercYearEntity, Year> {

    @Query("SELECT y.year FROM terc_year y ORDER BY y.year ASC")
    List<Year> findAllYearsOrdered();
}
