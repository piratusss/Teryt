package pl.apiraszewski.app.teryt.ai.tool;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.ai.tool.model.AddressCheckDto;
import pl.apiraszewski.app.teryt.ai.tool.model.UnitHistoryDto;
import pl.apiraszewski.app.teryt.ai.tool.model.UnitRankingDto;
import pl.apiraszewski.app.teryt.history.domain.model.RecordHistory;
import pl.apiraszewski.app.teryt.history.domain.model.RelatedUnit;
import pl.apiraszewski.app.teryt.history.domain.service.RegisterHistoryService;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory.YearPopulation;
import pl.apiraszewski.app.teryt.terc.domain.model.TercRanking;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingLevel;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingMetric;
import pl.apiraszewski.app.teryt.terc.domain.service.TercStatisticsService;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.model.GeocodingPrecision;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressGeocodingService;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic {@code @Tool} methods over statistics, history and addresses. Like in {@link TercSpatialTools}, results
 * are short and have no geometries.
 */
@Component
@RequiredArgsConstructor
public class TercDataTools {

  public static final int MAX_RANKED_UNITS = 20;
  private static final int POPULATION_YEAR_STEP = 5;

  private final TercStatisticsService statisticsService;
  private final RegisterHistoryService historyService;
  private final AddressGeocodingService geocodingService;

  @Tool(
      name = "rankUnits",
      description = "Zwraca ranking jednostek TERC według liczby ludności, powierzchni albo gęstości zaludnienia, policzony przez bazę danych. "
          + "Użyj go do pytań o największe, najmniejsze, najludniejsze lub najgęściej zaludnione województwa, powiaty lub gminy, "
          + "w całej Polsce albo w jednym województwie lub powiecie. Zwraca kody TERC, ludność, powierzchnię i gęstość. "
          + "Nie szukaj wtedy każdej jednostki osobno."
  )
  public UnitRankingDto rankUnits(
      @ToolParam(description = "Szczebel jednostek: VOIVODESHIP (województwa), DISTRICT (powiaty) albo COMMUNE (gminy i miasta).") String level,
      @ToolParam(description = "Miara: POPULATION (ludność), AREA (powierzchnia) albo DENSITY (gęstość zaludnienia).") String metric,
      @ToolParam(description = "true: od największej wartości, false: od najmniejszej.") boolean descending,
      @ToolParam(required = false, description = "Kod TERC województwa (2 cyfry) lub powiatu (4 cyfry), do którego ograniczyć ranking. "
          + "Pomiń dla całej Polski. Kod musi pochodzić z wyniku searchTercSemantic lub od użytkownika.") String withinTercCode,
      @ToolParam(description = "Liczba jednostek od 1 do 20, tyle, o ile prosi użytkownik; domyślnie 5.") int limit
  ) {
    RankingMetric rankingMetric = ToolParameters.parseEnum(RankingMetric.class, metric, "metric");
    TercRanking ranking = statisticsService.rank(ToolParameters.parseEnum(RankingLevel.class, level, "level"), rankingMetric, descending,
        withinTercCode, Math.clamp(limit, 1, MAX_RANKED_UNITS));
    return new UnitRankingDto(rankingMetric.name(), ranking.year(), ranking.total(), ranking.units().stream()
        .map(unit -> new UnitRankingDto.Unit(unit.position(), unit.tercCode(), unit.name(), unit.type(), unit.district(), unit.voivodeship(),
            unit.population(), unit.areaKm2(), unit.populationPerKm2()))
        .toList());
  }

  @Tool(
      name = "getUnitHistory",
      description = "Zwraca historię jednostki TERC: zmiany nazwy i typu od 2017 roku, jednostki, które zastąpiła lub które ją zastąpiły "
          + "(np. gdy wieś została miastem), oraz liczbę ludności od 1995 roku. Użyj go do pytań o zmiany w czasie, nieaktualne kody TERC "
          + "i o to, jak zmieniła się liczba mieszkańców. certain=false oznacza powiązanie tylko po nazwie. "
          + "Miasto i obszar wiejski z tą samą nazwą to dwie części gminy miejsko-wiejskiej, a nie jej kolejne etapy."
  )
  public UnitHistoryDto getUnitHistory(
      @ToolParam(description = "Kod TERC (2, 4 lub 7 cyfr), także nieaktualny. Kod musi pochodzić z wyniku searchTercSemantic lub od użytkownika.")
      String tercCode
  ) {
    RecordHistory history = historyService.findTerc(tercCode)
        .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono jednostki TERC o kodzie: " + tercCode));
    PopulationHistory population = statisticsService.findPopulation(history.code()).orElse(null);
    return new UnitHistoryDto(
        history.code(),
        history.current(),
        history.versions().stream()
            .map(version -> new UnitHistoryDto.Version(version.name(), version.type(), version.yearFrom(), version.yearTo()))
            .toList(),
        toRelated(history.predecessors()),
        toRelated(history.successors()),
        population == null ? List.of() : selectYears(population.years()),
        population == null ? null : population.change(),
        population == null ? null : population.changePercent()
    );
  }

  @Tool(
      name = "verifyAddress",
      description = "Sprawdza polski adres podany tekstem w urzędowym rejestrze adresów PRG: czy budynek istnieje, w jakiej gminie, powiecie "
          + "i województwie leży oraz jego współrzędne. Użyj go zawsze, gdy użytkownik podaje adres z numerem domu lub ulicą. "
          + "buildingExists: TAK, NIE albo NIE_SPRAWDZONO (brak danych, nie wolno wtedy twierdzić, że adres nie istnieje). "
          + "coordinatesOf mówi, co wskazują współrzędne: BUILDING (budynek), STREET (ulica) albo LOCALITY (miejscowość). "
          + "postalCode to kod budynku z rejestru, a givenPostalCode to kod wpisany przez użytkownika, którego nie wolno nazywać potwierdzonym. "
          + "Jeśli note nie jest puste, przekaż tę uwagę użytkownikowi na początku odpowiedzi."
  )
  public AddressCheckDto verifyAddress(
      @ToolParam(description = "Pełny adres przepisany od użytkownika, np. 'ul. Marszałkowska 10, 00-590 Warszawa'.") String address
  ) {
    if (address == null || address.isBlank()) {
      throw new IllegalArgumentException("Adres (address) nie może być pusty.");
    }
    AddressGeocodingResult location = geocodingService.geocode(address.trim());
    AddressParseResult result = location.address();
    return new AddressCheckDto(
        result.status(),
        describeCheck(result.buildingExists()),
        result.cityName(),
        result.streetName(),
        result.houseNumber(),
        result.buildingPostalCode(),
        result.postalCode(),
        result.tercCode(),
        result.commune(),
        result.district(),
        result.voivodeship(),
        result.simcCode(),
        result.ulicCode(),
        location.precision() == GeocodingPrecision.NONE ? null : location.precision().name(),
        location.latitude(),
        location.longitude(),
        describeDifference(result)
    );
  }

  /** Written out for the model, because a small one does not draw it from the status. */
  private static String describeDifference(AddressParseResult result) {
    List<String> notes = new ArrayList<>();
    if (result.corrected()) {
      notes.add("Zacznij odpowiedź od zdania, że w podanym adresie poprawiono literówkę. Nazwa z rejestru: "
          + (result.streetName() == null ? "" : result.streetType() + " " + result.streetName() + ", ") + result.cityName() + ".");
    }
    if (result.wrongPostalCode()) {
      notes.add("Kod pocztowy %s nie pasuje do znalezionego adresu (miejscowość %s, gmina %s). "
          .formatted(result.postalCode(), result.cityName(), result.commune())
          + (result.buildingPostalCode() == null
          ? "Napisz, że kod jest błędny albo chodzi o inną miejscowość. Nie podawaj innego kodu, bo to narzędzie go nie zwraca."
          : "Napisz, że podany kod jest błędny, a kod tego budynku w rejestrze to %s.".formatted(result.buildingPostalCode())));
    } else if (Boolean.TRUE.equals(result.buildingExists()) && result.postalCode() != null && result.buildingPostalCode() == null) {
      notes.add("Kodu pocztowego %s nie sprawdzono, bo rejestr nie ma kodu tego budynku.".formatted(result.postalCode()));
    }
    return notes.isEmpty() ? null : String.join(" ", notes);
  }

  private static String describeCheck(Boolean buildingExists) {
    if (buildingExists == null) {
      return "NIE_SPRAWDZONO";
    }
    return buildingExists ? "TAK" : "NIE";
  }

  private static List<UnitHistoryDto.Related> toRelated(List<RelatedUnit> units) {
    return units.stream().map(unit -> new UnitHistoryDto.Related(unit.tercCode(), unit.name(), unit.type(), unit.certain())).toList();
  }

  /** The first and last year and every fifth one between them, to keep the answer short. */
  private static List<UnitHistoryDto.YearPopulation> selectYears(List<YearPopulation> years) {
    int first = years.getFirst().year();
    int last = years.getLast().year();
    return years.stream()
        .filter(item -> item.year() == first || item.year() == last || item.year() % POPULATION_YEAR_STEP == 0)
        .map(item -> new UnitHistoryDto.YearPopulation(item.year(), item.population()))
        .toList();
  }
}
