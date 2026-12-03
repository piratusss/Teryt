package pl.apiraszewski.app.teryt.verification.endpoint;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressVerificationService;
import pl.apiraszewski.app.teryt.verification.endpoint.mapper.AddressVerificationResponseMapper;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationRequest;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationResponse;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/verify-address")
@Tag(name = "AddressVerification", description = "AddressVerification API")
public class AddressVerificationController {

    private final AddressVerificationService addressVerificationService;
    private final AddressVerificationResponseMapper addressVerificationResponseMapper;

    @PostMapping()
    public List<AddressVerificationResponse> verifyAddress(@Valid @RequestBody AddressVerificationRequest request) {
        Map<String, Boolean> results = addressVerificationService.verifyAddressExists(
            request.getTeryt(),
            request.getSimc(),
            request.getUlic(),
            request.getHouseNumbers()
        );

        return results.entrySet().stream()
            .map(addressVerificationResponseMapper::toAddressVerificationResponseFromMapEntry)
            .toList();
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "Parse raw unstructured address string and verify building existence")
    @PostMapping("/parse")
    public pl.apiraszewski.app.teryt.verification.endpoint.model.AddressParseResponse parseAddress(
        @Valid @RequestBody pl.apiraszewski.app.teryt.verification.endpoint.model.AddressParseRequest request
    ) {
        var parseResult = addressVerificationService.parseAndVerifyAddress(request.getRawAddress());
        return addressVerificationResponseMapper.toAddressParseResponse(parseResult);
    }
}
