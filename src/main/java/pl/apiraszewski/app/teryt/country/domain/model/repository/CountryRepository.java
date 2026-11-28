package pl.apiraszewski.app.teryt.country.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.apiraszewski.app.teryt.country.domain.model.entity.CountryEntity;

import java.util.List;

public interface CountryRepository extends JpaRepository<CountryEntity, String> {

  List<CountryEntity> findByPolishNameContainsIgnoreCase(String polishName);

  List<CountryEntity> findByEnglishNameContainsIgnoreCase(String englishName);
}
