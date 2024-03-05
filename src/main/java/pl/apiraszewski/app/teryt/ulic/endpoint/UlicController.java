package pl.apiraszewski.app.teryt.ulic.endpoint;

import static pl.apiraszewski.app.teryt.ulic.endpoint.mapper.UlicMapper.TERC_MAPPER;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;
import pl.apiraszewski.app.teryt.ulic.endpoint.mapper.UlicMapper;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicListResponse;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/ulic")
@Tag(name = "Ulic", description = "Ulic API")
public class UlicController {

  private final UlicService ulicService;


  @GetMapping("/voivodeship/{voivodeshipId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByVoivodeship(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> voivodeshipStreets = this.ulicService.voivodeshipStreets(voivodeshipId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(voivodeshipStreets);

    return ResponseEntity.ok(response);
  }

  @GetMapping("/voivodeship/{voivodeshipId}/district/{districtId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByDistrict(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> districtStreets = this.ulicService.districtStreets(voivodeshipId, districtId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(districtStreets);

    return ResponseEntity.ok(response);
  }

  @GetMapping("/voivodeship/{voivodeshipId}/district/{districtId}/communes/{communesId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByCommunity(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @PathVariable String communesId, @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> communityStreets = this.ulicService.communesStreets(communesId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(communityStreets);

    return ResponseEntity.ok(response);
  }

  @GetMapping("/code/{tercCode}")
  public ResponseEntity<UlicListResponse> getStreetsByTercCode(@PathVariable String tercCode) {

    final Set<UlicDetails> communityStreets = this.ulicService.streetsByTercCode(tercCode);
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(communityStreets);

    return ResponseEntity.ok(response);
  }

  @GetMapping("/{symbol}")
  public ResponseEntity<UlicListResponse> getStreetsBySymbolByYear(
      @Parameter(required = true, allowEmptyValue = false, description = "Symbol from the simc database ") @PathVariable String symbol,
      @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> streetsByCodeAndYear = this.ulicService.streetsBySymAndYear(symbol,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(streetsByCodeAndYear);

    return ResponseEntity.ok(response);
  }

}
