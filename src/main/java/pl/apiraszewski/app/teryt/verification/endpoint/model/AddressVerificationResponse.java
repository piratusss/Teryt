package pl.apiraszewski.app.teryt.verification.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class AddressVerificationResponse {

    private String houseNo;
    /** {@code null} when the addresses of this voivodeship were not imported, so nothing was checked. */
    private Boolean exists;

}
