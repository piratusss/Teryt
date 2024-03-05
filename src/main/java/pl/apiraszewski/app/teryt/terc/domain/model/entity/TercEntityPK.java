package pl.apiraszewski.app.teryt.terc.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;


import java.io.Serializable;
import java.time.Year;


@NoArgsConstructor(access = AccessLevel.PACKAGE)
@AllArgsConstructor
@Getter
@EqualsAndHashCode
@Embeddable
public class TercEntityPK implements Serializable {

    @NotNull
    @Size(min = 2, max = 7)
    @Column(name = "code")
    private TercCode code;

    @NotNull
    @Column(name = "year")
    private Year year;

}
