
package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.CommuneProjection;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntityPK;


import java.time.Year;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface TercRepository extends JpaRepository<TercEntity, TercEntityPK> {

    Collection<TercEntity> findByNameIgnoreCaseAndIdYearOrderByIdYearDesc(
            String community, Year Year);

    Set<TercEntity> findByDistrictIsNullAndIdYear(Year year);

    Optional<TercEntity> findByVoivodeshipAndDistrictIsNull(String voivodeship);


    Optional<TercEntity> findByVoivodeshipAndDistrictAndCommunityIsNull(String voivodeship, String district);

    Set<TercEntity> findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(String voivodeships, Year year);

    Set<TercEntity> findByDistrict(String district);

    Set<TercEntity> findByCommunityIsNotNullAndVoivodeshipAndDistrictAndIdYear(String voivodeship, String district, Year year);

    Set<TercEntity> findByCommunityIsNotNullAndVoivodeshipAndIdYearOrderByName(String voivodeship, Year year);

    @Query(value = "SELECT * FROM terc WHERE code LIKE :code || '%' and year = :year", nativeQuery = true)
    Set<TercEntity> matchByCode(@Param("code") String code, @Param("year") int year);

    @Query(value = "SELECT * FROM terc WHERE lower(terc.name) LIKE lower('%' ||  :name || '%') and year = :year order by name", nativeQuery = true)
    List<TercEntity> searchByName(@Param("name") String name, @Param("year") int year);

    @Query(value = "SELECT distinct year FROM terc order by year ASC", nativeQuery = true)
    List<Integer> getAllYearOrderByYear();

    default Optional<TercEntity> findByCommunityName(String community, int year) {
        return findByNameIgnoreCaseAndIdYearOrderByIdYearDesc(community, Year.of(year)).stream().findFirst();
    }

    default Optional<TercEntity> findByCodeAndIdYear(@NotNull TercCode code, int year) {
        return findById(new TercEntityPK(code, Year.of(year)));
    }

    boolean existsByIdYear(Year year);

    Set<TercEntity> findByIdYear(Year year);

    @Query("select p.id.code as tercCode, p.name as name, t2.name as district, t3.name as voivodeship, p.category as  category " +
            " from terc p " +
            " left join terc  t2 on (t2.district = p.district and t2.voivodeship = p.voivodeship and t2.community is null and t2.id.year = p.id.year) " +
            " left join terc  t3 on (t3.voivodeship = p.voivodeship and t3.community is null and t3.district is null and t3.id.year = p.id.year) " +
            " where p.id.year = :year and p.community is not null order by p.name, t3.id.code, t2.id.code,  p.category")
    List<CommuneProjection> findAllCommune(@Param("year") Year year);

    @Query("select p.id.code as tercCode, p.name as name, t2.name as district, t3.name as voivodeship, p.category as  category " +
            " from terc p " +
            " left join terc  t2 on (t2.district = p.district and t2.voivodeship = p.voivodeship and t2.community is null and t2.id.year = p.id.year) " +
            " left join terc  t3 on (t3.voivodeship = p.voivodeship and t3.community is null and t3.district is null and t3.id.year = p.id.year) " +
            " where p.id.year = :year and p.community is not null and cast(p.id.code as String) like :code% order by p.name, t3.id.code, t2.id.code,  p.category")
    List<CommuneProjection> findAllCommuneWithParent(@Param("code") String code, @Param("year") Year year);

}
