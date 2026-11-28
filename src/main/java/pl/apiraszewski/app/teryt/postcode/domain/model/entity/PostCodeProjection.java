package pl.apiraszewski.app.teryt.postcode.domain.model.entity;

import java.time.Year;

public interface PostCodeProjection {
    String getPostCode();

    String getTercCode();

    String getSimcCode();

    String getUlicCode();

    Year getYear();


}
