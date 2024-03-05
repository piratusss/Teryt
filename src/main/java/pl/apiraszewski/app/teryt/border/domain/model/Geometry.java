package pl.apiraszewski.app.teryt.border.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Geometry {

    private String type;
    private Object coordinates;
}
