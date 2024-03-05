package pl.apiraszewski.app.teryt.border.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class Border {

    private String geometry;
    private TercCode tercCode;
}
