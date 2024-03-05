package pl.apiraszewski.app.teryt.postcode.domain.model;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Year;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class PostCodeDetails {

    private String postCode;

    private String tercCode;

    private String simcCode;

    private String ulicCode;

    private Year year;
}
