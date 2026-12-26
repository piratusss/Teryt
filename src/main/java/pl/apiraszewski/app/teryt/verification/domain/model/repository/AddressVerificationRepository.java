package pl.apiraszewski.app.teryt.verification.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingEntity;

import java.util.Collection;
import java.util.Set;

/** House numbers are given and returned in the form of {@code HouseNumber.normalize}. */
public interface AddressVerificationRepository extends JpaRepository<BuildingEntity, Long> {

  @Query(value = "SELECT DISTINCT house_no_norm FROM buildings WHERE simc = :simc AND ulic = :ulic AND house_no_norm IN (:houseNumbers)",
      nativeQuery = true)
  Set<String> findOnStreet(@Param("simc") String simc, @Param("ulic") String ulic, @Param("houseNumbers") Collection<String> houseNumbers);

  @Query(value = "SELECT EXISTS (SELECT 1 FROM buildings WHERE simc = :simc)", nativeQuery = true)
  boolean hasAddresses(@Param("simc") String simc);

  /** A street without a valid ULIC code has a null code but a name, so it does not count as "no street". */
  @Query(value = "SELECT DISTINCT house_no_norm FROM buildings WHERE simc = :simc AND ulic IS NULL AND street IS NULL AND house_no_norm IN (:houseNumbers)",
      nativeQuery = true)
  Set<String> findWithoutStreet(@Param("simc") String simc, @Param("houseNumbers") Collection<String> houseNumbers);
}
