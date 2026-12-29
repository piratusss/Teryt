package pl.apiraszewski.app.teryt.ulic.domain.model.repository;

import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;

import java.time.Year;
import java.util.List;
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

    @Query("SELECT u FROM ulic u WHERE u.yearTo = :year")
    List<UlicEntity> findByYearTo(@Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.yearFrom = :year")
    Set<UlicEntity> findByYearFrom(@Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.code = :code AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findByCodeAndYear(@Param("code") String code, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.sym = :sym AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Set<UlicEntity> findBySymAndYear(@Param("sym") String sym, @Param("year") Year year);

    @Query("SELECT u FROM ulic u WHERE u.sym IN :syms AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    List<UlicEntity> findBySymsAndYear(@Param("syms") Collection<String> syms, @Param("year") Year year);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM ulic WHERE immutable_unaccent(lower(name_1)) = :name AND year_from <= :year AND (year_to IS NULL OR year_to >= :year))", nativeQuery = true)
    boolean existsByNormalizedName(@Param("name") String name, @Param("year") int year);

    @Query("SELECT u FROM ulic u WHERE u.sym = :sym AND u.symUl = :symUl AND u.yearFrom <= :year AND (u.yearTo IS NULL OR u.yearTo >= :year)")
    Optional<UlicEntity> findBySymAndSymUlAndYear(@Param("sym") String sym, @Param("symUl") String symUl, @Param("year") Year year);

    /** One street of each name: a street code means the same name in the whole country. */
    @Query(value = """
        SELECT u.* FROM unnest(CAST(:codes AS varchar[])) AS c(code)
        CROSS JOIN LATERAL (
            SELECT * FROM ulic
            WHERE sym_ul = c.code AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)
            LIMIT 1
        ) u
        """, nativeQuery = true)
    List<UlicEntity> findOneByEachCode(@Param("codes") String[] codes, @Param("year") int year);

    @Query(value = "SELECT * FROM ulic WHERE lower(ulic.name_1) LIKE lower('%' || :#{escape(#name)} || '%') AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)", nativeQuery = true)
    Set<UlicEntity> searchByName(@Param("name") String name, @Param("year") int year);

    @Query(value = "SELECT * FROM ulic WHERE (lower(ulic.name_1) LIKE lower('%' || :#{escape(#phrase)} || '%') OR immutable_unaccent(lower(ulic.name_1)) LIKE immutable_unaccent(lower('%' || :#{escape(#phrase)} || '%'))) AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY (lower(ulic.name_1) = lower(:phrase)) DESC, (lower(ulic.name_1) LIKE lower(:#{escape(#phrase)} || '%')) DESC, ulic.name_1 ASC LIMIT :limit", nativeQuery = true)
    List<UlicEntity> autocompleteByName(@Param("phrase") String phrase, @Param("year") int year, @Param("limit") int limit);

    @Query(value = "SELECT * FROM ulic WHERE sym IN (:syms) AND translate(immutable_unaccent(lower(name_1)), '.\"''', '') IN (:names) AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)", nativeQuery = true)
    List<UlicEntity> findBySymsAndNormalizedNames(@Param("syms") Collection<String> syms, @Param("names") Collection<String> names, @Param("year") int year);
}
