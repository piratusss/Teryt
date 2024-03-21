package pl.apiraszewski.app.teryt.simc.domain.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntityPK;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * SimcImportService is a class that provides methods for importing SIMC data from a CSV file.
 */
@AllArgsConstructor
@Service
@Slf4j
@Transactional
public class SimcImportService {

  private SimcRepository simcRepository;

  public void importSimc(MultipartFile file) throws IOException {
    InputStream inputStream = file.getInputStream();
    try {
      BufferedReader fileReader = new BufferedReader(new InputStreamReader(inputStream, "UTF-8"));
      CSVParser csvParser = CSVFormat.newFormat(';').withFirstRecordAsHeader()
          .parse(fileReader);
      Iterable<CSVRecord> csvRecords = csvParser.getRecords();
      List<CSVRecord> result =
          StreamSupport.stream(csvRecords.spliterator(), false)
              .collect(Collectors.toList());
      Year year = Year.of(Integer.valueOf(result.get(0).get("STAN_NA").substring(0, 4)));
      Set<SimcEntity> byIdYear = simcRepository.findByIdYear(year);

      if (byIdYear.size() > 0) {
        simcRepository.deleteAll(byIdYear);
        log.info("Removed all data in simc table");
      }
//            csvRecords = csvParser.getRecords();
      log.info("Start to create new data");
      for (CSVRecord csvRecord : result) {
        int size = csvRecord.size();
        log.debug("Size" + size);
        if (size < 7) {
          break;
        }
        String woj = csvRecord.get("\uFEFFWOJ");
        String pow = csvRecord.get("POW");
        String gmi = csvRecord.get("GMI");
        String rodz = csvRecord.get("RODZ_GMI");
        String rm = csvRecord.get("RM");
        String mz = csvRecord.get("MZ");
        String nazwa = csvRecord.get("NAZWA");
        String sym = csvRecord.get("SYM");
        String symPod = csvRecord.get("SYMPOD");
        String stan_na = csvRecord.get("STAN_NA");

        SimcEntity simc = new SimcEntity();
        simc.setId(new SimcEntityPK(sym, symPod, Year.of(Integer.valueOf(stan_na.substring(0, 4)))));
        simc.setCategory(rodz.isEmpty() ? ' ' : rodz.charAt(0));
        simc.setVoivodeship(woj);
        simc.setDistrict(pow);
        simc.setCommunity(gmi);
        simc.setName(nazwa);
        simc.setRm(rm);
        simc.setMz(mz.isEmpty() ? ' ' : mz.charAt(0));
        simc.setCode(woj + pow + gmi + rodz);

        simcRepository.save(simc);
      }
      log.info("Csv parsed with success");

    } catch (IOException e) {
      throw new RuntimeException("fail to parse CSV file: " + e.getMessage());
    }
  }
}
