package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import pl.apiraszewski.app.teryt.BaseIT;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the address parser over {@code address/address-parse-cases.json}. Codes come from the test registers; only the
 * fields listed in a case are compared.
 */
class AddressParserCasesTestIT extends BaseIT {

  private static final ObjectMapper MAPPER = JsonMapper.builder().build();

  @Autowired
  private AddressVerificationService service;

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("cases")
  void parsesAddress(String group, String rawAddress, Map<String, Object> expected) {
    Map<?, ?> result = MAPPER.convertValue(service.parseAndVerifyAddress(rawAddress), Map.class);

    Map<String, Object> actual = new LinkedHashMap<>();
    expected.keySet().forEach(field -> actual.put(field, result.get(field)));
    assertThat(actual).isEqualTo(expected);
  }

  static Stream<Arguments> cases() throws IOException {
    try (InputStream input = new ClassPathResource("address/address-parse-cases.json").getInputStream()) {
      return Stream.of(MAPPER.readValue(input, AddressCase[].class))
          .map(c -> Arguments.of(c.group(), c.rawAddress(), c.expected()));
    }
  }

  record AddressCase(String group, String rawAddress, Map<String, Object> expected) {
  }
}
