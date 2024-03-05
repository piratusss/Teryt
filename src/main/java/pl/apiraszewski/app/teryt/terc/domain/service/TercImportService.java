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

@AllArgsConstructor
@Service
@Slf4j
@Transactional
public class TercImportService {

    private TercRepository tercRepository;

    public void importTerc(MultipartFile file) throws IOException {
        InputStream inputStream = file.getInputStream();
        BufferedReader fileReader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        importTerc(fileReader);
    }

    public void importTerc() throws IOException {
        Resource resource = new ClassPathResource("/csv/terc/TERC_Urzedowy_2021-10-13.csv");
        File file = resource.getFile();
        Reader in = new FileReader(file);
        importTerc(in);

    }

    private void importTerc(Reader reader) throws IOException {
        Iterable<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader);
        List<CSVRecord> result =
                StreamSupport.stream(records.spliterator(), false)
                        .collect(Collectors.toList());
        Year year = Year.of(Integer.valueOf(result.get(0).get("STAN_NA").substring(0, 4)));
        Set<TercEntity> byIdYear = tercRepository.findByIdYear(year);
        if (byIdYear.size() > 0) {
            tercRepository.deleteAll(byIdYear);
            log.info("Removed all data in ulic table");
        }


//        records = records.iterator().
        for (CSVRecord record : result) {

            int size = record.size();
            log.debug("Size" + size);
            if (size < 7) {
                break;
            }
            String woj = record.get("\uFEFFWOJ");
            String pow = record.get("POW");
            String gmi = record.get("GMI");
            String rodz = record.get("RODZ");
            String nazwa = record.get("NAZWA");
            String nazwa_dod = record.get("NAZWA_DOD");
            String stan_na = record.get("STAN_NA");

            TercEntity terc = new TercEntity();
            terc.setId(new TercEntityPK(new TercCode(woj + pow + gmi + rodz), Year.of(Integer.valueOf(stan_na.substring(0, 4)))));
            terc.setCategory(rodz.isEmpty() ? null : rodz.charAt(0));
            terc.setVoivodeship(woj);
            terc.setDistrict((pow == null || pow.isBlank()) ? null : pow);
            terc.setCommunity((gmi==null||pow.isBlank())? null: gmi);
            terc.setName(nazwa);
            terc.setType(nazwa_dod);
            tercRepository.save(terc);


        }
    }
}
