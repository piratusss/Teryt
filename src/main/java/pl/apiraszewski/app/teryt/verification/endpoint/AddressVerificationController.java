package pl.apiraszewski.app.teryt.verification.endpoint;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressVerificationService;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationRequest;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationResponse;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/verify-address")
@Tag(name = "AddressVerification", description = "AddressVerification API")
public class AddressVerificationController {

    private final AddressVerificationService addressVerificationService;

    @PostMapping()
    public List<AddressVerificationResponse> verifyAddress(@RequestBody AddressVerificationRequest request) {
        return addressVerificationService.getAddressExistenceVerification(request);
    }
}
