package pl.apiraszewski.app.teryt.ulic.endpoint;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicImportService;

import java.io.IOException;
import java.text.ParseException;


/**
 * UlicImportController is a REST controller class that handles the import of ULIC data from a CSV file.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/ulic/csv")
@Transactional
@Slf4j
@Hidden
public class UlicImportController {

    private final UlicImportService ulicImportService;

    @PostMapping("/upload")
    public ResponseEntity importUlic(@RequestParam("file") MultipartFile file) throws IOException, ParseException {
        ulicImportService.importUlic(file);
        return ResponseEntity.ok().build();
    }

}
