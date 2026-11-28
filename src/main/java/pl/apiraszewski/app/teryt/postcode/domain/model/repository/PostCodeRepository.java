package pl.apiraszewski.app.teryt.postcode.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pl.apiraszewski.app.teryt.postcode.domain.model.entity.PostCodeEntity;
import pl.apiraszewski.app.teryt.postcode.domain.model.entity.PostCodeEntityPK;
import pl.apiraszewski.app.teryt.postcode.domain.model.entity.PostCodeProjection;


import java.time.Year;
import java.util.List;

public interface PostCodeRepository extends JpaRepository<PostCodeEntity, PostCodeEntityPK> {
    @Query("select p.id.tercCode as tercCode, p.id.postCode as postCode, p.id.year as year, p.simcCode as simcCode, p.ulicCode as  ulicCode " +
            " from postCode p " +
            " where p.id.year = :year and p.id.postCode = :postCode")
    List<PostCodeProjection> findByIdPostCodeAndIdYear(String postCode, Year year);

    @Query("select p.id.tercCode as tercCode, p.id.postCode as postCode, p.id.year as year, p.simcCode as simcCode, p.ulicCode as  ulicCode " +
            " from postCode p " +
            " where p.id.year = :year and p.id.postCode like %:postCode%")
    List<PostCodeProjection> searchByIdPostCodeAndIdYear(String postCode, Year year);

    boolean existsByIdYear(Year year);

    @Query(value = "SELECT distinct year FROM post_code order by year ASC", nativeQuery = true)
    List<Integer> getAllYearOrderByYear();

}
