package pl.apiraszewski.app.teryt.verification.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.model.ReverseGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressGeocodingService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/address")
@Tag(name = "Address geocoding", description = "Coordinates of addresses and addresses at coordinates, from official PRG data")
public class AddressGeocodingController {

  private final AddressGeocodingService geocodingService;

  @GetMapping("/reverse")
  @Operation(summary = "Find the commune and the nearest addresses of a point",
      description = "addressesChecked=false means that addresses of this voivodeship are not loaded, so the empty list says nothing.")
  public ReverseGeocodingResult reverse(
      @RequestParam double lat,
      @RequestParam double lon,
      @Parameter(description = "Search radius in metres, up to 1000") @RequestParam(defaultValue = "100") double radiusM,
      @Parameter(description = "Number of addresses, 1 to 20") @RequestParam(defaultValue = "1") int limit
  ) {
    return geocodingService.reverse(lat, lon, radiusM, limit);
  }

  @GetMapping("/geocode")
  @Operation(summary = "Find coordinates of an address",
      description = "precision tells what the coordinates point at: BUILDING, STREET, LOCALITY or NONE when nothing was found.")
  public AddressGeocodingResult geocode(
      @Parameter(description = "Address as text, for example: ul. Marszałkowska 10, 00-590 Warszawa") @RequestParam String address
  ) {
    return geocodingService.geocode(address);
  }
}
