package pl.apiraszewski.app.teryt.verification.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class AddressVerificationResponse {

    private String houseNo;
    private boolean exists;

}
