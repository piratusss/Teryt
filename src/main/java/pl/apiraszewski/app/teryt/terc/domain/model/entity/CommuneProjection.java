package pl.apiraszewski.app.teryt.terc.domain.model.entity;

import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

public interface CommuneProjection {
    TercCode getTercCode();

    String getName();

    String getDistrict();

    String getVoivodeship();

    Character getCategory();
}
