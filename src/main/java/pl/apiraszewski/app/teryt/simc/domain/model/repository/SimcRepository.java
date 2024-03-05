package pl.apiraszewski.app.teryt.simc.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntityPK;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface SimcRepository extends JpaRepository<SimcEntity, SimcEntityPK> {

    Set<SimcEntity> findByVoivodeshipAndIdYear(String voivodeship, Year year);

    Set<SimcEntity> findByVoivodeshipAndDistrictAndIdYear(String voivodeship, String district, Year year);

//    Set<SimcEntity> findByVoivodeshipAndDistrictAndCommunityAndIdYear(String voivodeship, String district, String community , Year year);

    Set<SimcEntity> findByVoivodeshipAndDistrictAndCommunityAndIdYear(String voivodeship, String district, String community, Year year);

    Set<SimcEntity> findByIdYear(Year year);

    Set<SimcEntity> findByCodeAndIdYear(String code, Year year);

    Set<SimcEntity> findByCode(String code);

    Optional<SimcEntity> findByIdSymbolAndIdYear(String symbol, Year year);

    boolean existsByIdYear(Year year);

    @Query(value = "SELECT distinct year FROM simc order by year ASC", nativeQuery = true)
    List<Integer> getAllYearOrderByYear();

    @Query(value = "SELECT * FROM simc WHERE lower(simc.name) LIKE lower('%' ||  :name || '%') and year = :year", nativeQuery = true)
    Set<SimcEntity> searchByName(@Param("name") String name, @Param("year") int year);

    @Query(value = "SELECT * FROM simc WHERE lower(simc.name) LIKE lower('%' ||  :name || '%') and year = :year and symbol like simc.symbol_pod", nativeQuery = true)
    Set<SimcEntity> searchByNameBasic(@Param("name") String name, @Param("year") int year);
}
