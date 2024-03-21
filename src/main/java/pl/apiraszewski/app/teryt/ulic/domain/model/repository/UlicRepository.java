package pl.apiraszewski.app.teryt.ulic.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntityPK;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The UlicRepository interface provides methods to access and manipulate UlicEntity objects.
 * It extends the JpaRepository interface, which provides generic CRUD operations on UlicEntity objects.
 */
public interface UlicRepository extends JpaRepository<UlicEntity, UlicEntityPK> {

    Set<UlicEntity> findByVoivodeshipAndIdYear(String voivodeship, Year year);

    Set<UlicEntity> findByVoivodeshipAndDistrictAndIdYear(String voivodeship, String district, Year year);

    Set<UlicEntity> findByVoivodeshipAndDistrictAndCommunityAndIdYear(String voivodeship, String district, String community, Year year);

    Set<UlicEntity> findByIdYear(Year year);

    Set<UlicEntity> findByCodeAndIdYear(String code, Year year);

    Set<UlicEntity> findByCode(String code);

    Set<UlicEntity> findByIdSymAndIdYear(String code, Year year);

    Optional<UlicEntity> findByIdSymAndIdSymUlAndIdYear(String sym, String sym_ul, Year year);

    boolean existsByIdYear(Year year);

    @Query(value = "SELECT distinct year FROM ulic order by year ASC", nativeQuery = true)
    List<Integer> getAllYearOrderByYear();

}
