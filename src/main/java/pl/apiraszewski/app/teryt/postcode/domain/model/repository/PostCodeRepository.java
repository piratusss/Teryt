package pl.apiraszewski.app.teryt.postcode.domain.model.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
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

    @Query("select distinct p.id.tercCode as tercCode, p.id.postCode as postCode, p.id.year as year, p.simcCode as simcCode, p.ulicCode as  ulicCode " +
            " from postCode p " +
            " where p.id.year = :year and p.id.postCode like %:#{escape(#postCode)}% escape :#{escapeCharacter()} " +
            " order by p.id.postCode, p.id.tercCode, p.simcCode, p.ulicCode")
    Slice<PostCodeProjection> searchByIdPostCodeAndIdYear(String postCode, Year year, Pageable pageable);

    /** Entries of the given post code from the newest year that has it. */
    @Query("select p.id.tercCode as tercCode, p.id.postCode as postCode, p.id.year as year, p.simcCode as simcCode, p.ulicCode as  ulicCode " +
            " from postCode p " +
            " where p.id.postCode = :postCode and p.id.year = (select max(n.id.year) from postCode n where n.id.postCode = :postCode)")
    List<PostCodeProjection> findNewestByPostCode(String postCode);

    /** Entries of the matching post codes, each from the newest year that has the code. */
    @Query("select distinct p.id.tercCode as tercCode, p.id.postCode as postCode, p.id.year as year, p.simcCode as simcCode, p.ulicCode as  ulicCode " +
            " from postCode p " +
            " join (select c.id.postCode as postCode, max(c.id.year) as year from postCode c " +
            "       where c.id.postCode like %:#{escape(#postCode)}% escape :#{escapeCharacter()} group by c.id.postCode) n " +
            " on n.postCode = p.id.postCode and n.year = p.id.year " +
            " order by p.id.postCode, p.id.tercCode, p.simcCode, p.ulicCode")
    Slice<PostCodeProjection> searchNewestByPostCode(String postCode, Pageable pageable);

    boolean existsByIdYear(Year year);

}
