package pl.apiraszewski.app.teryt.simc.domain.model.repository;

import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcLocality;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface SimcRepository extends JpaRepository<SimcEntity, UUID> {

    @Query("SELECT s FROM simc s WHERE s.voivodeship = :voivodeship AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Set<SimcEntity> findByVoivodeshipAndYear(@Param("voivodeship") String voivodeship, @Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.voivodeship = :voivodeship AND s.district = :district AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Set<SimcEntity> findByVoivodeshipAndDistrictAndYear(@Param("voivodeship") String voivodeship, @Param("district") String district, @Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.voivodeship = :voivodeship AND s.district = :district AND s.community = :community AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Set<SimcEntity> findByVoivodeshipAndDistrictAndCommunityAndYear(@Param("voivodeship") String voivodeship, @Param("district") String district, @Param("community") String community, @Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Set<SimcEntity> findActiveByYear(@Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.yearTo = :year")
    List<SimcEntity> findByYearTo(@Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.yearFrom = :year")
    Set<SimcEntity> findByYearFrom(@Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.code = :code AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Set<SimcEntity> findByCodeAndYear(@Param("code") String code, @Param("year") Year year);

    Set<SimcEntity> findByCode(String code);

    Optional<SimcEntity> findFirstBySymbolAndYearToIsNull(String symbol);

    Optional<SimcEntity> findFirstByVoivodeshipAndDistrictAndRmAndYearToIsNull(String voivodeship, String district, String rm);

    @Query("SELECT s FROM simc s WHERE s.symbol = :symbol AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    Optional<SimcEntity> findBySymbolAndYear(@Param("symbol") String symbol, @Param("year") Year year);

    @Query(value = "SELECT * FROM simc WHERE lower(simc.name) LIKE lower('%' || :#{escape(#name)} || '%') AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY name, symbol, id", nativeQuery = true)
    Slice<SimcEntity> searchByName(@Param("name") String name, @Param("year") int year, Pageable pageable);

    @Query(value = "SELECT * FROM simc WHERE lower(simc.name) LIKE lower('%' || :#{escape(#name)} || '%') AND symbol = symbol_pod AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY name, symbol, id", nativeQuery = true)
    Slice<SimcEntity> searchByNameBasic(@Param("name") String name, @Param("year") int year, Pageable pageable);

    @Query(value = "SELECT * FROM simc WHERE (lower(simc.name) LIKE lower('%' || :#{escape(#phrase)} || '%') OR immutable_unaccent(lower(simc.name)) LIKE immutable_unaccent(lower('%' || :#{escape(#phrase)} || '%'))) AND year_from <= :year AND (year_to IS NULL OR year_to >= :year) ORDER BY (lower(simc.name) = lower(:phrase)) DESC, (lower(simc.name) LIKE lower(:#{escape(#phrase)} || '%')) DESC, simc.name ASC LIMIT :limit", nativeQuery = true)
    List<SimcEntity> autocompleteByName(@Param("phrase") String phrase, @Param("year") int year, @Param("limit") int limit);

    @Query(value = "SELECT * FROM simc WHERE immutable_unaccent(lower(name)) IN (:names) AND year_from <= :year AND (year_to IS NULL OR year_to >= :year)", nativeQuery = true)
    List<SimcEntity> findByNormalizedNames(@Param("names") Collection<String> names, @Param("year") int year);

    @Query(value = """
        SELECT s.symbol AS "symbol", s.name AS "name", s.code AS "tercCode", g.latitude AS "latitude", g.longitude AS "longitude",
               g.genitive AS "genitive", g.adjective AS "adjective"
        FROM simc s LEFT JOIN simc_geography g ON g.symbol = s.symbol
        WHERE s.symbol = :symbol AND s.year_to IS NULL
        """, nativeQuery = true)
    Optional<SimcLocality> findLocality(@Param("symbol") String symbol);

    @Query("SELECT s FROM simc s WHERE s.symbol IN :symbols AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    List<SimcEntity> findBySymbolsAndYear(@Param("symbols") Collection<String> symbols, @Param("year") Year year);

    @Query("SELECT s FROM simc s WHERE s.rm IN ('95', '98') AND concat(s.voivodeship, s.district) IN :districtCodes AND s.yearFrom <= :year AND (s.yearTo IS NULL OR s.yearTo >= :year)")
    List<SimcEntity> findCityDistricts(@Param("districtCodes") Collection<String> districtCodes, @Param("year") Year year);
}
