package pl.apiraszewski.app.teryt.border.endpoint;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.border.domain.service.BorderService;
import pl.apiraszewski.app.teryt.border.endpoint.mapper.BorderResponseMapper;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderResponse;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderListResponse;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderTercCodeRespone;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.time.Year;
import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/border")
@Slf4j
public class BorderController {

  private final BorderService borderService;

  private final BorderResponseMapper borderResponseMapper;

  @GetMapping("/voivodeships")
  public ResponseEntity<BorderListResponse> getVoivodeships(@RequestParam(required = false) Optional<Integer> year) {
    List<Border> voivodeships = this.borderService.voivodeships(Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(voivodeships);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/voivodeships/{voivodeshipId}/districts")
  public ResponseEntity<BorderListResponse> getDistricts(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {
    List<Border> districts = this.borderService.districts(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(districts);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/voivodeships/{voivodeshipId}/districts/{districtId}/communes")
  public ResponseEntity<BorderListResponse> getCommunes(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @RequestParam(required = false) Optional<Integer> year) {
    List<Border> communes = this.borderService.communes(new TercCode(districtId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(communes);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/voivodeships/{voivodeshipId}/communes")
  public ResponseEntity<BorderListResponse> getCommunes(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {
    List<Border> borders = this.borderService.communes(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(borders);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/{tercCode}")
  public ResponseEntity<BorderResponse> getBorder(@RequestParam(required = false) Optional<Integer> year, @PathVariable String tercCode) {
    Border border = this.borderService.getByTercCode(new TercCode(tercCode), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderResponse = this.borderResponseMapper.mapBorderToBorderListResponse(border);
    return ResponseEntity.ok(borderResponse);
  }

  @GetMapping("/{tercCode}/find")
  public ResponseEntity<BorderTercCodeRespone> getFindBorder(@RequestParam(required = false) Optional<Integer> year, @PathVariable String tercCode) {
    final var border = this.borderService.findByTercCode(tercCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    if (border != null) {
      return ResponseEntity.ok(new BorderTercCodeRespone(border));
    } else {
      return ResponseEntity.notFound().build();
    }
  }
}
