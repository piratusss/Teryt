package pl.apiraszewski.app.teryt.postcode.domain.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "postCode")
@Table(name = "post_code")
public class PostCodeEntity {


    @EmbeddedId
    private PostCodeEntityPK id;


    @Column(name = "simc_code")
    private String simcCode;

    @Column(name = "ulic_code")
    private String ulicCode;

    public PostCodeDetails toPostCodeDetails() {
        return new PostCodeDetails(this.id.getPostCode(), this.id.getTercCode(), this.getSimcCode(), this.getUlicCode(), this.id.getYear());
    }

}
