package pl.apiraszewski.app.teryt.simc.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;


import java.io.Serializable;
import java.time.Year;

@NoArgsConstructor(access = AccessLevel.PACKAGE)
@AllArgsConstructor
@Getter
@EqualsAndHashCode
@Embeddable
public class SimcEntityPK  implements Serializable {

    @NotNull
    @Size(min = 1, max = 7)
    @Column(name = "symbol")
    private String symbol;

    @NotNull
    @Size(min = 1, max = 100)
    @Column(name = "symbol_pod")
    private String symbol_pod;

    @NotNull
    @Column(name = "year")
    private Year year;

}
