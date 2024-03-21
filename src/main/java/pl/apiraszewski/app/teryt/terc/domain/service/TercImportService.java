package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntityPK;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * This class handles the importing of TERC data from a CSV file into the database.
 * It provides methods to import the data from a given file or from a default file, and save it to the database.
 */
@AllArgsConstructor
@Service
@Slf4j
@Transactional
public class TercImportService {

  private TercRepository tercRepository;

  /**
   * Imports Terc data from a CSV file into the database.
   *
   * @param file The CSV file to import.
   * @throws IOException If an I/O error occurs.
   */
  public void importTerc(MultipartFile file) throws IOException {
    InputStream inputStream = file.getInputStream();
    BufferedReader fileReader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
    importTerc(fileReader);
  }


  /**
   * Imports Terc data from a default CSV file into the database.
   * The default CSV file is located at '/csv/terc/TERC_Urzedowy_2021-10-13.csv'.
   * The method parses the CSV file, retrieves the necessary data, and saves it to the database.
   *
   * @throws IOException If an I/O error occurs.
   */
  public void importTerc() throws IOException {
    Resource resource = new ClassPathResource("/csv/terc/TERC_Urzedowy_2021-10-13.csv");
    File file = resource.getFile();
    Reader in = new FileReader(file);
    importTerc(in);

  }

  /**
   * Imports Terc data from a CSV file into the database.
   *
   * @param reader The reader for the CSV file to be imported.
   * @throws IOException if an I/O error occurs while reading the CSV file.
   */
  private void importTerc(Reader reader) throws IOException {
    Iterable<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader);
    List<CSVRecord> recordsList =
        StreamSupport.stream(records.spliterator(), false)
            .collect(Collectors.toList());
    Year year = retrieveYearFromRecord(recordsList.get(0));
    Set<TercEntity> entitiesFromSameYear = tercRepository.findByIdYear(year);
    if (!entitiesFromSameYear.isEmpty()) {
      tercRepository.deleteAll(entitiesFromSameYear);
      log.info("Removed all data in ulic table");
    }

    for (CSVRecord record : recordsList) {
      int size = record.size();
      log.debug("Size: " + size);
      if (size < 7) {
        break;
      }
      TercEntity terc = createTercEntityFromRecord(record);
      tercRepository.save(terc);
    }
  }

  private Year retrieveYearFromRecord(CSVRecord record) {
    String date = record.get("STAN_NA");
    return Year.of(Integer.valueOf(date.substring(0, 4)));
  }

  private TercEntity createTercEntityFromRecord(CSVRecord record) {
    String woj = record.get("\uFEFFWOJ");
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ");
    String nazwa = record.get("NAZWA");
    String nazwa_dod = record.get("NAZWA_DOD");
    String stan_na = record.get("STAN_NA");
    TercEntity terc = new TercEntity();
    terc.setId(new TercEntityPK(new TercCode(woj + pow + gmi + rodz), retrieveYearFromRecord(record)));
    terc.setCategory(rodz.isEmpty() ? null : rodz.charAt(0));
    terc.setVoivodeship(woj);
    terc.setDistrict(getFieldOrNullIfBlank(pow));
    terc.setCommunity(getFieldOrNullIfBlank(gmi));
    terc.setName(nazwa);
    terc.setType(nazwa_dod);
    return terc;
  }

  private String getFieldOrNullIfBlank(String field) {
    return (field == null || field.isBlank()) ? null : field;
  }
}
