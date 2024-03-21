package pl.apiraszewski.app.teryt.border.domain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.FileCopyUtils;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.time.Year;
import java.util.Iterator;
import java.util.Optional;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Class that handles importing border data from JSON files into the database.
 * The imported data includes voivodeships, districts, and communes borders.
 */
@Service
@Slf4j
@AllArgsConstructor
@Transactional
public class BorderImportService {

  private final ObjectMapper objectMapper;

  private final TercService tercService;

  private final BorderRepository borderRepository;

  public void importVoivodeshipBorder(Year year) throws JsonProcessingException {
    Resource resource = new ClassPathResource("/border/A01_Granice_wojewodztw_" + year.getValue() + ".json");
    String json = resourceAsString(resource);
    importData(json, year, TercLevel.VOIVODESHIP);
  }

  public void importDistrictsBorder(Year year) throws JsonProcessingException {
    Resource resource = new ClassPathResource("/border/A02_Granice_powiatow_" + year.getValue() + ".json");
    String json = resourceAsString(resource);
    importData(json, year, null);
  }

  public void importCommunesBorder(Year year) throws JsonProcessingException {
    Resource resource = new ClassPathResource("/border/A03_Granice_gmin_" + year.getValue() + ".json");
    String json = resourceAsString(resource);
    importData(json, year, null);
  }

  private void importData(String json, Year year, TercLevel tercLevel) throws JsonProcessingException {
    JsonNode rootNode = objectMapper.readTree(json);
    log.debug(rootNode.asText());
    Iterator<JsonNode> features = rootNode.get("features").elements();
    while (features.hasNext()) {
        JsonNode node = features.next();
        JsonNode geometry = node.get("geometry");
        String geometryValue = geometry.toString();
        JsonNode properties = node.get("properties");
        String terc = properties.get("JPT_KOD_JE").asText();
        TercDetails byTercCode = tercService.getByTercCode(new TercCode(terc), Optional.of(year));
        if (tercLevel == null || byTercCode.level().equals(tercLevel)) {
          BorderEntity borderEntity = new BorderEntity();
          borderEntity.setGeometry(geometryValue);
          borderEntity.setTercCode(new TercCode(byTercCode.code().toString()));
          borderEntity.setUuid(UUID.randomUUID());

          borderRepository.save(borderEntity);
        }
    }
  }

  public static String resourceAsString(Resource resource) {
    try (Reader reader = new InputStreamReader(resource.getInputStream(), UTF_8)) {
      return FileCopyUtils.copyToString(reader);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
