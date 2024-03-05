package pl.apiraszewski.app.teryt.postcode.domain.model.enitty;

import java.time.Year;

public interface PostCodeProjection {
    String getPostCode();

    String getTercCode();

    String getSimcCode();

    String getUlicCode();

    Year getYear();


}
