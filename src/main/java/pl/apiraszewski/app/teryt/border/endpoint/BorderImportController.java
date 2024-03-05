package pl.apiraszewski.app.teryt.border.endpoint;

import lombok.RequiredArgsConstructor;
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
public class BorderImportController {

  private final BorderImportService borderImportService;

  @GetMapping("")
  public ResponseEntity getVoivodeships(@RequestParam(required = true) Integer year) {
    List<String> status = new LinkedList<>();
    try {
      borderImportService.importVoivodeshipBorder(Year.of(year));
    } catch (Exception e) {

      status.add("importVoivodeshipBorder:  " + e.getMessage());

    }
    try {
      borderImportService.importDistrictsBorder(Year.of(year));
    } catch (Exception e) {
      status.add("importDistrictsBorder:  " + e.getMessage());
    }
    try {
      borderImportService.importCommunesBorder(Year.of(year));
    } catch (Exception e) {
      status.add("importCommunesBorder:  " + e.getMessage());
    }

    return ResponseEntity.ok(status);

  }

}
