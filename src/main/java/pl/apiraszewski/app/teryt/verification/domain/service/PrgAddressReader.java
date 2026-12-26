package pl.apiraszewski.app.teryt.verification.domain.service;

import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.verification.domain.model.PrgAddress;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Streams addresses from a PRG file (GML, one voivodeship, up to 1.6 GB). The file lists localities first, then streets,
 * then addresses pointing at them, so one pass is enough and only localities and streets stay in memory.
 */
@Component
public class PrgAddressReader {

  private static final String GML = "http://www.opengis.net/gml/3.2";
  private static final String XLINK = "http://www.w3.org/1999/xlink";

  private static final String PLACE = "AD_Miejscowosc";
  private static final String STREET = "AD_UlicaPlac";
  private static final String ADDRESS = "AD_PunktAdresowy";
  private static final Set<String> FEATURES = Set.of(PLACE, STREET, ADDRESS);
  private static final Set<String> TEXT_FIELDS = Set.of("lokalnyId", "poczatekWersjiObiektu", "nazwa", "identyfikatorSIMC",
      "nazwaPelna", "identyfikatorULIC", "numerPorzadkowy", "kodPocztowy", "pos");
  private static final Set<String> REFERENCES = Set.of("miejscowosc", "ulica2");

  private final XMLInputFactory factory;

  public PrgAddressReader() {
    factory = XMLInputFactory.newDefaultFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
  }

  /**
   * @throws XMLStreamException    when the file is not well-formed, for example cut off
   * @throws IllegalStateException when an address points at a locality or street missing from the file
   */
  public void read(InputStream gml, Consumer<PrgAddress> consumer) throws XMLStreamException {
    Map<String, NamedCode> places = new HashMap<>();
    Map<String, NamedCode> streets = new HashMap<>();
    Map<String, String> fields = new HashMap<>();
    String featureId = null;

    XMLStreamReader xml = factory.createXMLStreamReader(gml);
    try {
      while (xml.hasNext()) {
        int event = xml.next();
        if (event == XMLStreamConstants.START_ELEMENT) {
          String name = xml.getLocalName();
          if (FEATURES.contains(name)) {
            featureId = xml.getAttributeValue(GML, "id");
            fields.clear();
          } else if (REFERENCES.contains(name)) {
            fields.put(name, xml.getAttributeValue(XLINK, "href"));
          } else if (TEXT_FIELDS.contains(name)) {
            String text = xml.getElementText().strip();
            if (!text.isEmpty()) {
              fields.put(name, text);
            }
          }
        } else if (event == XMLStreamConstants.END_ELEMENT) {
          switch (xml.getLocalName()) {
            case PLACE -> places.put(featureId, new NamedCode(fields.get("identyfikatorSIMC"), fields.get("nazwa")));
            case STREET -> streets.put(featureId, new NamedCode(fields.get("identyfikatorULIC"), fields.get("nazwaPelna")));
            case ADDRESS -> consumer.accept(toAddress(fields, places, streets));
            default -> {
              // other elements carry no data of their own
            }
          }
        }
      }
    } finally {
      xml.close();
    }
  }

  private static PrgAddress toAddress(Map<String, String> fields, Map<String, NamedCode> places, Map<String, NamedCode> streets) {
    NamedCode place = resolve(fields.get("miejscowosc"), places);
    NamedCode street = resolve(fields.get("ulica2"), streets);
    String[] position = fields.containsKey("pos") ? fields.get("pos").split("\\s+") : new String[0];
    boolean located = position.length == 2;
    String version = fields.get("poczatekWersjiObiektu");
    return new PrgAddress(
        UUID.fromString(fields.get("lokalnyId")),
        place.code(),
        place.name(),
        street.code(),
        street.name(),
        fields.get("numerPorzadkowy"),
        fields.get("kodPocztowy"),
        located ? Double.valueOf(position[0]) : null,
        located ? Double.valueOf(position[1]) : null,
        version != null ? LocalDate.parse(version.substring(0, 10)) : null
    );
  }

  private static NamedCode resolve(String href, Map<String, NamedCode> targets) {
    if (href == null) {
      return NamedCode.NONE;
    }
    NamedCode target = targets.get(href.startsWith("#") ? href.substring(1) : href);
    if (target == null) {
      throw new IllegalStateException("PRG address refers to an unknown object: " + href);
    }
    return target;
  }

  private record NamedCode(String code, String name) {

    private static final NamedCode NONE = new NamedCode(null, null);
  }
}
