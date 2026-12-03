package pl.apiraszewski.app.teryt.border.endpoint;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.border.domain.service.BorderImportService;

import java.time.Year;
import java.util.LinkedList;
import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/border/import")
@Slf4j
public class BorderImportController {

  private final BorderImportService borderImportService;

  @GetMapping("")
  public ResponseEntity<List<String>> getVoivodeships(@RequestParam(required = true) Integer year) {
    List<String> status = new LinkedList<>();
    try {
      borderImportService.importVoivodeshipBorder(Year.of(year));
    } catch (Exception e) {
      log.error("Failed to import voivodeship borders for year {}", year, e);
      status.add("importVoivodeshipBorder: failed");
    }
    try {
      borderImportService.importDistrictsBorder(Year.of(year));
    } catch (Exception e) {
      log.error("Failed to import district borders for year {}", year, e);
      status.add("importDistrictsBorder: failed");
    }
    try {
      borderImportService.importCommunesBorder(Year.of(year));
    } catch (Exception e) {
      log.error("Failed to import commune borders for year {}", year, e);
      status.add("importCommunesBorder: failed");
    }

    return ResponseEntity.ok(status);

  }

}
