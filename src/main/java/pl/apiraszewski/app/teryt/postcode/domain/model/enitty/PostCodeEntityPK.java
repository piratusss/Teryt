package pl.apiraszewski.app.teryt.postcode.domain.model.enitty;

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


@NoArgsConstructor(access = AccessLevel.PUBLIC)
@AllArgsConstructor
@Getter
@EqualsAndHashCode
@Embeddable
public class PostCodeEntityPK implements Serializable {

    @NotNull
    @Size(min = 6, max = 6)
    @Column(name = "post_code")
    private String postCode;
    @NotNull
    @Size(min = 7, max = 7)
    @Column(name = "terc_code")
    private String tercCode;

    @NotNull
    @Column(name = "year")
    private Year year;

}
