package pl.apiraszewski.app.teryt.verification.endpoint.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class AddressVerificationRequest {

    /** Commune code, with or without the digit of the commune type. */
    @NotBlank
    @Pattern(regexp = "\\d{6,7}", message = "must have 6 or 7 digits")
    private String teryt;

    @NotBlank
    @Size(max = 10)
    private String simc;

    @Size(max = 20)
    private String ulic;

    @NotEmpty
    @Size(max = 100)
    private List<@NotBlank @Size(max = 32) String> houseNumbers;
}
