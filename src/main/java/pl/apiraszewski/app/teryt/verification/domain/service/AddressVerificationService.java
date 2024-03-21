package pl.apiraszewski.app.teryt.verification.domain.service;

import jakarta.validation.constraints.NotNull;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.verification.domain.mapper.AddressVerificationResponseMapper;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationRequest;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationResponse;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AddressVerificationService {

  private final AddressVerificationRepository repository;
  private final AddressVerificationResponseMapper addressVerificationResponseMapper;

  public List<AddressVerificationResponse> getAddressExistenceVerification(@NotNull AddressVerificationRequest addressVerificationRequest) {
    List<BuildingExistsProjection> addressesExistenceResults = repository.verifyAddressExists(
        addressVerificationRequest.getTeryt(),
        addressVerificationRequest.getSimc(),
        addressVerificationRequest.getUlic(),
        addressVerificationRequest.getHouseNumbers()
    );

    Map<String, Boolean> results = addressVerificationRequest.getHouseNumbers().stream()
        .collect(Collectors.toMap(Function.identity(), houseNo -> false));

    addressesExistenceResults.forEach(projection -> results.put(projection.getHouseNo(), projection.getExists()));

    return results.entrySet().stream()
        .map(addressVerificationResponseMapper::toAddressVerificationResponseFromMapEntry)
        .toList();
  }
}
