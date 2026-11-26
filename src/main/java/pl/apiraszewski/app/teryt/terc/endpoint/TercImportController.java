package pl.apiraszewski.app.teryt.terc.endpoint;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.terc.domain.service.TercImportService;

import java.io.IOException;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/terc/csv")
@Transactional
@Hidden
public class TercImportController {

    private final TercImportService tercImportService;

    @PostMapping("")
    public ResponseEntity<Void> importAllTerc() throws IOException {
        tercImportService.importAllTerc();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reimport")
    public ResponseEntity<Void> reimportAllTerc() throws IOException {
        tercImportService.reimportAllTerc();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/upload")
    public ResponseEntity<Void> uploadTerc(@RequestParam("file") MultipartFile file) throws IOException {
        tercImportService.importTerc(file);
        return ResponseEntity.ok().build();
    }
}
