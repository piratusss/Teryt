package pl.apiraszewski.app.teryt.simc.endpoint;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcImportService;

import java.io.IOException;

/**
 * Controller class for importing SIMC data from a CSV file.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/simc/csv")
@Transactional
@Hidden
public class SimcImportController {

    private final SimcImportService simcImportService;

    @PostMapping("/upload")
    public ResponseEntity uploadSimc(@RequestParam("file") MultipartFile file) throws IOException {
        simcImportService.importSimc(file);
        return ResponseEntity.ok().build();
    }

}
