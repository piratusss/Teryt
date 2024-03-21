package pl.apiraszewski.app.teryt.infrastructure.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

/**
 * The TercCodeConverter class is an implementation of the AttributeConverter interface to convert TercCode objects to String representation and vice versa.
 */
@Converter(autoApply = true)
public class TercCodeConverter implements AttributeConverter<TercCode, String> {

  @Override
  public String convertToDatabaseColumn(TercCode attribute) {
    if (attribute == null) {
      return null;
    } else {
      return attribute.code();
    }
  }

  @Override
  public TercCode convertToEntityAttribute(String dbData) {
    if (dbData == null) {
      return null;
    } else {
      return new TercCode(dbData);
    }
  }
}
