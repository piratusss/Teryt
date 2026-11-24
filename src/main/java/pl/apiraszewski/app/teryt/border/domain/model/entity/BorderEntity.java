package pl.apiraszewski.app.teryt.border.domain.model.entity;


import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import lombok.Data;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.util.UUID;

@Entity(name = "border")
@Data
@Table(name = "border")
public class BorderEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @NotNull
    @Column(name = "terc_code")
    private TercCode tercCode;
    @NotNull
    private String geometry;
}
