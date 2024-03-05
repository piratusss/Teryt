package pl.apiraszewski.app.teryt.verification.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingEntity;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;

import java.util.List;

public interface AddressVerificationRepository extends JpaRepository<BuildingEntity, Long> {

  @Query(value = "SELECT house_no as houseNo, CASE WHEN COUNT(*) > 0 THEN TRUE ELSE FALSE END as exists FROM buildings WHERE teryt = :teryt AND simc = :simc AND (ulic = :ulic OR ulic IS NULL) AND house_no IN (:houseNumbers) GROUP BY house_no;",
         nativeQuery = true)
  List<BuildingExistsProjection> verifyAddressExists(@Param("teryt") String teryt, @Param("simc") String simc, @Param("ulic") String ulic,
      @Param("houseNumbers") List<String> houseNumbers);
}
