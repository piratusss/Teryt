package pl.apiraszewski.app.teryt.ulic.domain.model.entity;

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
public class UlicEntityPK implements Serializable {
    @NotNull
    @Size(min = 0, max = 7)
    @Column(name = "sym")
    private String sym;
    @NotNull
    @Size(min = 0, max = 7)
    @Column(name = "sym_ul")
    private String symUl;

    @NotNull
    @Column(name = "year")
    private Year year;

}
