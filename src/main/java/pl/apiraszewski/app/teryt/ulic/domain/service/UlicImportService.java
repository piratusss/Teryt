package pl.apiraszewski.app.teryt.ulic.domain.service;

import java.nio.charset.StandardCharsets;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntityPK;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.ParseException;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * The UlicImportService class is responsible for importing ULIC data from a CSV file.
 */
@AllArgsConstructor
@Service
@Slf4j
@Transactional
public class UlicImportService {

    private UlicRepository ulicRepository;

    public void importUlic(MultipartFile file) throws IOException, ParseException {
        InputStream inputStream = file.getInputStream();

        try {
            BufferedReader fileReader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));

            CSVParser csvParser = CSVFormat.newFormat(';').withFirstRecordAsHeader()
                    .parse(fileReader);
            Iterable<CSVRecord> csvRecords = csvParser.getRecords();
            List<CSVRecord> result =
                    StreamSupport.stream(csvRecords.spliterator(), false)
                            .toList();
            Year year = Year.of(Integer.valueOf(result.get(0).get("STAN_NA").substring(0, 4)));
            Set<UlicEntity> byIdYear = ulicRepository.findByIdYear(year);

            if(!byIdYear.isEmpty()) {
                ulicRepository.deleteAll(byIdYear);
                log.info("Removed all data in ulic table");
            }
//            csvRecords = csvParser.getRecords();
            for (CSVRecord csvRecord : result) {
                int size = csvRecord.size();
                log.debug("Size" + size);
                if (size < 7) {
                    break;
                }
                String woj = csvRecord.get(0);
                String pow = csvRecord.get("POW");
                String gmi = csvRecord.get("GMI");
                String rodz = csvRecord.get("RODZ_GMI");
                String sym = csvRecord.get("SYM");
                String symUl = csvRecord.get("SYM_UL");
                String cecha = csvRecord.get("CECHA");
                String nazwa1 = csvRecord.get("NAZWA_1");
                String nazwa2 = csvRecord.get("NAZWA_2");
                String stanNa = csvRecord.get("STAN_NA");

                UlicEntity ulic = new UlicEntity();
                ulic.setId(new UlicEntityPK(sym, symUl, Year.of(Integer.valueOf(stanNa.substring(0, 4)))));
                ulic.setCategory(rodz.isEmpty() ? ' ' : rodz.charAt(0));
                ulic.setVoivodeship(woj);
                ulic.setDistrict(pow);
                ulic.setCommunity(gmi);
                ulic.setName1(nazwa1);
                ulic.setName2(nazwa2);
                ulic.setType(cecha);
                ulic.setCode(woj + pow + gmi + rodz);

                ulicRepository.save(ulic);
            }
            log.info("Csv parsed with success");

        } catch (IOException e) {
            throw new RuntimeException("fail to parse CSV file: " + e.getMessage());
        }

    }

}
