package pl.apiraszewski.app.teryt.verification.domain.service;

import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AddressVerificationService {

  private final AddressVerificationRepository repository;

  public Map<String, Boolean> verifyAddressExists(String teryt, String simc, String ulic, @NotNull List<String> houseNumbers) {
    List<BuildingExistsProjection> addressesExistenceResults = repository.verifyAddressExists(
        teryt,
        simc,
        ulic,
        houseNumbers
    );

    Map<String, Boolean> results = houseNumbers.stream()
        .distinct()
        .collect(Collectors.toMap(Function.identity(), houseNo -> false, (existing, replacement) -> existing));

    addressesExistenceResults.forEach(projection -> results.put(projection.getHouseNo(), projection.getExists()));

    return results;
  }
}
