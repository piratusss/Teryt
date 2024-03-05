package pl.apiraszewski.app.teryt.verification.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class AddressVerificationRequest {

    private String teryt;
    private String simc;
    private String ulic;
    private List<String> houseNumbers;
}
