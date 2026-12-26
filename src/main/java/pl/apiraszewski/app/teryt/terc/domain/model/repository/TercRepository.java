package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import org.springframework.data.domain.Slice;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercStatistics;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.CommuneProjection;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import java.time.Year;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TercRepository extends JpaRepository<TercEntity, UUID> {

    @Query("SELECT t FROM terc t WHERE lower(t.name) = lower(:community) AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year) ORDER BY t.yearFrom DESC")
    Collection<TercEntity> findByNameIgnoreCaseAndYear(@Param("community") String community, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.district IS NULL AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Set<TercEntity> findVoivodeshipsByYear(@Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.community IS NULL AND t.district IS NOT NULL AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Set<TercEntity> findDistrictsByYear(@Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.community IS NULL AND t.district IS NOT NULL AND t.voivodeship = :voivodeship AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Set<TercEntity> findDistrictsByVoivodeshipAndYear(@Param("voivodeship") String voivodeship, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.community IS NOT NULL AND t.voivodeship = :voivodeship AND t.district = :district AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Set<TercEntity> findCommunesByVoivodeshipAndDistrictAndYear(@Param("voivodeship") String voivodeship, @Param("district") String district, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.community IS NOT NULL AND t.voivodeship = :voivodeship AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year) ORDER BY t.name")
    Set<TercEntity> findCommunesByVoivodeshipAndYearOrderByName(@Param("voivodeship") String voivodeship, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.code = :code AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Optional<TercEntity> findByCodeAndYear(@Param("code") TercCode code, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.code IN :codes AND t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    List<TercEntity> findByCodesAndYear(@Param("codes") Collection<TercCode> codes, @Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year)")
    Set<TercEntity> findActiveByYear(@Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.yearFrom <= :year AND (t.yearTo IS NULL OR t.yearTo >= :year) ORDER BY t.code ASC, t.id ASC")
    Page<TercEntity> findActiveByYear(@Param("year") Year year, Pageable pageable);

    @Query("SELECT t FROM terc t WHERE t.yearFrom = :year")
    Set<TercEntity> findByYearFrom(@Param("year") Year year);

    @Query("SELECT t FROM terc t WHERE t.yearTo = :yearTo")
    List<TercEntity> findByYearTo(@Param("yearTo") Year yearTo);

    @Query(value = "SELECT * FROM terc WHERE code LIKE :#{escape(#code)} || '%' AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)", nativeQuery = true)
    Set<TercEntity> matchByCode(@Param("code") String code, @Param("year") int year);

    @Query(value = "SELECT * FROM terc WHERE lower(terc.name) LIKE lower('%' || :#{escape(#name)} || '%') AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY name, code, id", nativeQuery = true)
    Slice<TercEntity> searchByName(@Param("name") String name, @Param("year") int year, Pageable pageable);

    @Query(value = "SELECT * FROM terc WHERE (lower(terc.name) LIKE lower('%' || :#{escape(#phrase)} || '%') OR immutable_unaccent(lower(terc.name)) LIKE immutable_unaccent(lower('%' || :#{escape(#phrase)} || '%'))) AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY (lower(terc.name) = lower(:phrase)) DESC, (lower(terc.name) LIKE lower(:#{escape(#phrase)} || '%')) DESC, terc.name ASC LIMIT :limit", nativeQuery = true)
    List<TercEntity> autocompleteByName(@Param("phrase") String phrase, @Param("year") int year, @Param("limit") int limit);

    default Optional<TercEntity> findByCommunityName(String community, int year) {
        return findByNameIgnoreCaseAndYear(community, Year.of(year)).stream().findFirst();
    }

    default Optional<TercEntity> findByCodeAndIdYear(@NotNull TercCode code, int year) {
        return findByCodeAndYear(code, Year.of(year));
    }

    @Query("SELECT p.code as tercCode, p.name as name, t2.name as district, t3.name as voivodeship, p.category as category " +
            "FROM terc p " +
            "LEFT JOIN terc t2 ON (t2.district = p.district AND t2.voivodeship = p.voivodeship AND t2.community IS NULL " +
            "  AND t2.yearFrom <= :year AND (t2.yearTo IS NULL OR t2.yearTo >= :year)) " +
            "LEFT JOIN terc t3 ON (t3.voivodeship = p.voivodeship AND t3.community IS NULL AND t3.district IS NULL " +
            "  AND t3.yearFrom <= :year AND (t3.yearTo IS NULL OR t3.yearTo >= :year)) " +
            "WHERE p.community IS NOT NULL AND p.yearFrom <= :year AND (p.yearTo IS NULL OR p.yearTo >= :year) " +
            "ORDER BY p.name, t3.code, t2.code, p.category")
    List<CommuneProjection> findAllCommune(@Param("year") Year year);

    @Query("SELECT p.code as tercCode, p.name as name, t2.name as district, t3.name as voivodeship, p.category as category " +
            "FROM terc p " +
            "LEFT JOIN terc t2 ON (t2.district = p.district AND t2.voivodeship = p.voivodeship AND t2.community IS NULL " +
            "  AND t2.yearFrom <= :year AND (t2.yearTo IS NULL OR t2.yearTo >= :year)) " +
            "LEFT JOIN terc t3 ON (t3.voivodeship = p.voivodeship AND t3.community IS NULL AND t3.district IS NULL " +
            "  AND t3.yearFrom <= :year AND (t3.yearTo IS NULL OR t3.yearTo >= :year)) " +
            "WHERE p.community IS NOT NULL AND cast(p.code as String) LIKE :#{escape(#code)}% ESCAPE :#{escapeCharacter()} " +
            "  AND p.yearFrom <= :year AND (p.yearTo IS NULL OR p.yearTo >= :year) " +
            "ORDER BY p.name, t3.code, t2.code, p.category")
    List<CommuneProjection> findAllCommuneWithParent(@Param("code") String code, @Param("year") Year year);

    /** Newest statistics of the unit; the code is padded to 7 characters. */
    @Query(value = """
        SELECT TRIM(terc_code) AS "tercCode", year AS "year", area_m2 AS "areaM2", population AS "population"
        FROM terc_statistics WHERE terc_code = CAST(:code AS CHAR(7)) ORDER BY year DESC LIMIT 1
        """, nativeQuery = true)
    Optional<TercStatistics> findNewestStatistics(@Param("code") String code);
}
