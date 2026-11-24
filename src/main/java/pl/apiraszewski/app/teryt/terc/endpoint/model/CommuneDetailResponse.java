package pl.apiraszewski.app.teryt.terc.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class CommuneDetailResponse  {
    private String id;
    private String name;
    private String voivodeship;
    private String district;
    private Character category;
}
