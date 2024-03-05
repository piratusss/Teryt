package pl.apiraszewski.app.teryt.terc.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class CommuneDetails {

    private TercCode tercCode;
    private String name;
    private String voivodeship;
    private String district;
    private Character category;
}
