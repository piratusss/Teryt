package pl.apiraszewski.app.teryt.ulic.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;

import java.time.Year;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface UlicRepository extends JpaRepository<UlicEntity, UUID> {

    @Query("SELECT u FROM ulic u WHERE u.voivodeship = :voivodeship AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findByVoivodeshipAndYear(@Param("voivodeship") String voivodeship, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.voivodeship = :voivodeship AND u.district = :district AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findByVoivodeshipAndDistrictAndYear(@Param("voivodeship") String voivodeship, @Param("district") String district, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.voivodeship = :voivodeship AND u.district = :district AND u.community = :community AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findByVoivodeshipAndDistrictAndCommunityAndYear(@Param("voivodeship") String voivodeship, @Param("district") String district, @Param("community") String community, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findActiveByYear(@Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.yearFrom = :year")
    Set<UlicEntity> findByYearFrom(@Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.code = :code AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findByCodeAndYear(@Param("code") String code, @Param("year") Year year);

    Set<UlicEntity> findByCode(String code);

    @Query("SELECT u FROM ulic u WHERE u.sym = :sym AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findBySymAndYear(@Param("sym") String sym, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.sym = :sym AND u.symUl = :symUl AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Optional<UlicEntity> findBySymAndSymUlAndYear(@Param("sym") String sym, @Param("symUl") String symUl, @Param("year") Year year);

    @Query(value = "SELECT * FROM ulic WHERE lower(ulic.name_1) LIKE lower('%' || :name || '%') AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)", nativeQuery = true)
    Set<UlicEntity> searchByName(@Param("name") String name, @Param("year") int year);
}
