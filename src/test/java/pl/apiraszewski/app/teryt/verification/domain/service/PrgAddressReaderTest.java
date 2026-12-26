package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import pl.apiraszewski.app.teryt.verification.domain.model.PrgAddress;

import javax.xml.stream.XMLStreamException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrgAddressReaderTest {

  private final PrgAddressReader reader = new PrgAddressReader();

  @Test
  void readsAddressWithStreetAndPlace() throws Exception {
    assertThat(read(testFile()).getFirst()).isEqualTo(new PrgAddress(
        UUID.fromString("00000000-0000-4000-8000-000000000001"), "0935989", "Bolesławiec", "17011", "Polna", "7a",
        "59-700", 274352.0, 391551.0, LocalDate.of(2026, 12, 22)));
  }

  @Test
  void readsAllAddressesInOrder() throws Exception {
    List<PrgAddress> addresses = read(testFile());

    assertThat(addresses).extracting(PrgAddress::houseNumber).containsExactly("7a", "5", "10/12", "1", "1", "10/12");
    assertThat(addresses.get(1).ulic()).isNull();
    assertThat(addresses.get(1).streetName()).isNull();
    assertThat(addresses.get(3).ulic()).isNull();
    assertThat(addresses.get(3).streetName()).isEqualTo("Akacjowa & Dębowa");
    assertThat(addresses.get(4).simc()).isNull();
  }

  @Test
  void rejectsDanglingReference() throws Exception {
    String gml = new String(testFile(), StandardCharsets.UTF_8)
        .replace("<prgad:miejscowosc xlink:href=\"#M2\"/>", "<prgad:miejscowosc xlink:href=\"#MISSING\"/>");

    assertThatThrownBy(() -> read(gml.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("MISSING");
  }

  @Test
  void doesNotResolveExternalEntities(@TempDir Path directory) throws Exception {
    Path secret = Files.writeString(directory.resolve("secret.txt"), "TOP-SECRET");
    String gml = new String(testFile(), StandardCharsets.UTF_8)
        .replace("<gml:FeatureCollection", "<!DOCTYPE x [<!ENTITY leak SYSTEM \"" + secret.toUri() + "\">]>\n<gml:FeatureCollection")
        .replace(">7a<", ">&leak;<");

    List<PrgAddress> addresses = new ArrayList<>();
    try {
      reader.read(new ByteArrayInputStream(gml.getBytes(StandardCharsets.UTF_8)), addresses::add);
    } catch (XMLStreamException e) {
      assertThat(e.getMessage()).doesNotContain("TOP-SECRET");
    }
    assertThat(addresses.toString()).doesNotContain("TOP-SECRET");
  }

  @Test
  void failsOnTruncatedFile() throws Exception {
    byte[] gml = testFile();

    assertThatThrownBy(() -> read(Arrays.copyOf(gml, gml.length * 3 / 4))).isInstanceOf(XMLStreamException.class);
  }

  private List<PrgAddress> read(byte[] gml) throws XMLStreamException {
    List<PrgAddress> addresses = new ArrayList<>();
    reader.read(new ByteArrayInputStream(gml), addresses::add);
    return addresses;
  }

  private static byte[] testFile() throws IOException {
    return new ClassPathResource("prg/02_test.gml").getContentAsByteArray();
  }
}
