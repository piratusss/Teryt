
package pl.apiraszewski.app.teryt.border.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface BorderRepository extends JpaRepository<BorderEntity, UUID> {

    List<BorderEntity> findByTercCodeIn(Set<TercCode> tercCode);

    @Query(value = "SELECT * from border  where terc_code like :#{escape(#tercCode)} || '%' ", nativeQuery = true)
    List<BorderEntity> findByTercCode(@Param("tercCode") String tercCode);

    @Query(value = "SELECT * FROM border WHERE geom IS NOT NULL AND ST_Contains(geom, ST_SetSRID(ST_MakePoint(:lon, :lat), 4326))", nativeQuery = true)
    List<BorderEntity> findByCoordinates(@Param("lon") double lon, @Param("lat") double lat);

    /**
     * The bounding box lets the GiST index on "geom" reject distant borders before the exact check. One degree is longer than
     * 50 km up to 63° N, which covers every point within 500 km of Poland.
     */
    @Query(value = "SELECT * FROM border WHERE geom && ST_Expand(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326), :radiusMeters / 50000.0) AND ST_DWithin(geom::geography, ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography, :radiusMeters) ORDER BY ST_Distance(geom::geography, ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography) ASC LIMIT :limit", nativeQuery = true)
    List<BorderEntity> findNearby(@Param("lon") double lon, @Param("lat") double lat, @Param("radiusMeters") double radiusMeters, @Param("limit") int limit);

    @Query(value = "SELECT b.uuid, b.terc_code, CASE WHEN :tolerance > 0 AND b.geom IS NOT NULL THEN ST_AsGeoJSON(ST_SimplifyPreserveTopology(b.geom, :tolerance)) ELSE b.geometry END AS geometry FROM border b WHERE b.terc_code = :tercCode", nativeQuery = true)
    List<BorderEntity> findByTercCodeWithTolerance(@Param("tercCode") String tercCode, @Param("tolerance") double tolerance);
}
