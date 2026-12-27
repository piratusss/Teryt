package pl.apiraszewski.app.teryt.terc.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.terc.domain.model.NutsUnits;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory;
import pl.apiraszewski.app.teryt.terc.domain.model.TercRanking;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingLevel;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingMetric;
import pl.apiraszewski.app.teryt.terc.domain.service.TercStatisticsService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/terc")
@Tag(name = "TERC statistics", description = "Rankings, population by year and European NUTS codes")
public class TercStatisticsController {

  private final TercStatisticsService statisticsService;

  @GetMapping("/ranking")
  @Operation(summary = "Rank units by population, area or density", description = "Uses the newest area (GUGiK) and population (GUS).")
  public TercRanking getRanking(
      @RequestParam(defaultValue = "COMMUNE") RankingLevel level,
      @RequestParam(defaultValue = "POPULATION") RankingMetric metric,
      @Parameter(description = "true = largest first") @RequestParam(defaultValue = "true") boolean descending,
      @Parameter(description = "Voivodeship or district that contains the units") @RequestParam(required = false) String within,
      @Parameter(description = "Number of units, 1 to 100") @RequestParam(defaultValue = "10") int limit
  ) {
    return statisticsService.rank(level, metric, descending, within, limit);
  }

  @GetMapping("/{tercCode}/population")
  @Operation(summary = "Population of a unit at the end of each year since 1995", description = "Source: Statistics Poland (GUS), Local Data Bank.")
  public ResponseEntity<PopulationHistory> getPopulation(@PathVariable String tercCode) {
    return ResponseEntity.of(statisticsService.findPopulation(tercCode));
  }

  @GetMapping("/{tercCode}/nuts")
  @Operation(summary = "European statistical units (NUTS 2024) of a voivodeship, district or commune")
  public ResponseEntity<NutsUnits> getNuts(@PathVariable String tercCode) {
    return ResponseEntity.of(statisticsService.findNuts(tercCode));
  }
}
