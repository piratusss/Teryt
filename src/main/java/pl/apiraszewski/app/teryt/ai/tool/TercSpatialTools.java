package pl.apiraszewski.app.teryt.ai.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.ai.tool.model.TercAdjacentUnitDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercAdjacentUnitsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercNearbyUnitDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercSemanticCandidate;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitDetailsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitsInRadiusDto;
import pl.apiraszewski.app.teryt.border.domain.model.TercAdjacentUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercNearbyUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercUnitSpatialInfo;
import pl.apiraszewski.app.teryt.border.domain.model.repository.TercSpatialRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercHybridMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Deterministic Spring AI {@code @Tool} suite exposing hybrid semantic/lexical search (pgvector + pg_trgm RRF)
 * and PostGIS spatial queries over Polish TERC administrative units. All responses are lightweight DTOs without
 * raw WKB/GeoJSON geometries.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TercSpatialTools {

  public static final int SEMANTIC_TOP_K = 5;
  public static final double MAX_RADIUS_KM = 100.0;
  public static final int MAX_RESULTS_LIMIT = 50;
  /** Units that the model should write out; the tool still returns up to {@link #MAX_RESULTS_LIMIT}. */
  public static final int MAX_LISTED_UNITS = 20;
  public static final int MAX_QUERY_LENGTH = 500;

  private final EmbeddingModel embeddingModel;
  private final TercEmbeddingRepository tercEmbeddingRepository;
  private final TercSpatialRepository tercSpatialRepository;
  private final TercRepository tercRepository;
  private final TercYearRepository tercYearRepository;

  @Tool(
      name = "searchTercSemantic",
      description = "Wyszukuje hybrydowo (pgvector + pg_trgm/unaccent z fuzją rankingów RRF) jednostki podziału terytorialnego Polski TERC "
          + "(województwa, powiaty, gminy, miasta, dzielnice) na podstawie nazwy lub opisu tekstowego "
          + "(odporne na brak polskich znaków, odmianę, literówki i nazwy potoczne). "
          + "Zwraca TOP 5 najbardziej dopasowanych kandydatów (kod TERC, nazwa, typ, województwo, wynik dopasowania RRF score — im wyższy, tym lepsze dopasowanie). "
          + "Użyj tego narzędzia zawsze w pierwszej kolejności, gdy nie masz jeszcze pewnego kodu TERC."
  )
  public List<TercSemanticCandidate> searchTercSemantic(
      @ToolParam(description = "Zapytanie tekstowe opisujące jednostkę TERC, np. 'gmina Karpacz dolnośląskie', 'powiat piaseczyński' lub 'Warszawa'.")
      String query
  ) {
    if (query == null || query.isBlank()) {
      throw new IllegalArgumentException("Zapytanie tekstowe (query) nie może być puste.");
    }
    String trimmedQuery = query.trim();
    if (trimmedQuery.length() > MAX_QUERY_LENGTH) {
      throw new IllegalArgumentException(
          "Zapytanie tekstowe (query) przekracza maksymalną długość " + MAX_QUERY_LENGTH + " znaków."
      );
    }

    log.debug("Tool searchTercSemantic (hybrid RRF) invoked for query length={}", trimmedQuery.length());
    float[] queryEmbedding = embeddingModel.embed(trimmedQuery);
    List<TercHybridMatch> matches = tercEmbeddingRepository.findTopKHybrid(
        trimmedQuery,
        queryEmbedding,
        SEMANTIC_TOP_K
    );

    return matches.stream()
        .limit(SEMANTIC_TOP_K)
        .map(match -> new TercSemanticCandidate(
            match.tercCode(),
            match.name(),
            match.type(),
            match.voivodeship(),
            round(match.rrfScore(), 6)
        ))
        .toList();
  }

  @Tool(
      name = "getUnitDetails",
      description = "Pobiera pełne, oficjalne dane jednostki TERC (kod TERC, nazwa, typ, szczebel administracyjny, powiat, województwo) "
          + "oraz współrzędne środka geometrycznego (centroidLat, centroidLon w WGS84), powierzchnię w km² (areaKm2, dane GUGiK) "
          + "i liczbę mieszkańców (population, dane GUS; null oznacza brak danych). Nie zwraca surowych geometrii WKB/GeoJSON."
  )
  public TercUnitDetailsDto getUnitDetails(
      @ToolParam(description = "Kod TERC jednostki terytorialnej: 2 cyfry dla województwa (np. '14'), 4 cyfry dla powiatu (np. '1465', '0201'), 7 cyfr dla gminy (np. '1465011', '0201011')."
          + " Kod musi pochodzić z wyniku searchTercSemantic lub od użytkownika, nigdy z pamięci ani z przykładu.")
      String tercCode
  ) {
    int year = resolveLatestYear();
    TercUnitSpatialInfo info = resolveUnitOrThrow(tercCode, year);

    return new TercUnitDetailsDto(
        info.tercCode(),
        info.name(),
        info.type(),
        info.level().getPolishName(),
        info.voivodeship(),
        info.district(),
        info.centroidLat(),
        info.centroidLon(),
        info.areaKm2(),
        info.population()
    );
  }

  @Tool(
      name = "findUnitsInRadius",
      description = "Wyszukuje w PostGIS (ST_DWithin) jednostki TERC tego samego szczebla (województwa, powiaty lub gminy) "
          + "leżące w zadanym promieniu w kilometrach od granic wskazanej jednostki TERC, posortowane rosnąco według odległości (distanceKm). "
          + "Obowiązują twarde limity bezpieczeństwa: promień radiusKm musi być z przedziału (0, 100.0] km, a liczba wyników jest ograniczona do maksymalnie 50 (LIMIT 50)."
  )
  public TercUnitsInRadiusDto findUnitsInRadius(
      @ToolParam(description = "Kod TERC jednostki referencyjnej (2 cyfry dla województwa, 4 dla powiatu, 7 dla gminy, np. '1465011')."
          + " Kod musi pochodzić z wyniku searchTercSemantic lub od użytkownika, nigdy z pamięci ani z przykładu.")
      String tercCode,
      @ToolParam(description = "Promień wyszukiwania w kilometrach — wartość dodatnia, maksymalnie 100.0 km.")
      double radiusKm
  ) {
    validateRadiusKm(radiusKm);

    int year = resolveLatestYear();
    TercUnitSpatialInfo source = resolveUnitWithGeometryOrThrow(tercCode, year);
    String paddedCode = new TercCode(source.tercCode()).code();

    log.debug("Tool findUnitsInRadius invoked for tercCode={}, level={}, radiusKm={}",
        source.tercCode(), source.level(), radiusKm);

    List<TercNearbyUnitInfo> nearby = tercSpatialRepository.findUnitsInRadius(
        paddedCode,
        source.level(),
        year,
        radiusKm * 1000.0,
        MAX_RESULTS_LIMIT
    );

    List<TercNearbyUnitDto> units = nearby.stream()
        .limit(MAX_RESULTS_LIMIT)
        .map(item -> new TercNearbyUnitDto(
            item.tercCode(),
            item.name(),
            item.type(),
            item.voivodeship(),
            item.district(),
            item.distanceKm()
        ))
        .toList();

    return new TercUnitsInRadiusDto(
        source.tercCode(),
        source.name(),
        source.level().getPolishName(),
        radiusKm,
        MAX_RESULTS_LIMIT,
        units.size(),
        units,
        longListNote(units.size())
    );
  }

  @Tool(
      name = "findAdjacentUnits",
      description = "Wyszukuje w PostGIS (ST_Touches / ST_Intersects) wszystkie sąsiednie jednostki TERC tego samego szczebla "
          + "graniczące bezpośrednio ze wskazaną jednostką (sąsiednie województwa dla województwa, sąsiednie powiaty i miasta na prawach powiatu dla powiatu, "
          + "sąsiednie gminy dla gminy). Zwraca lekką listę sąsiadów bez surowych geometrii."
  )
  public TercAdjacentUnitsDto findAdjacentUnits(
      @ToolParam(description = "Kod TERC jednostki, dla której szukamy bezpośrednich sąsiadów tego samego szczebla (2, 4 lub 7 cyfr, np. '14', '1465', '0201011')."
          + " Kod musi pochodzić z wyniku searchTercSemantic lub od użytkownika, nigdy z pamięci ani z przykładu.")
      String tercCode
  ) {
    int year = resolveLatestYear();
    TercUnitSpatialInfo source = resolveUnitWithGeometryOrThrow(tercCode, year);
    String paddedCode = new TercCode(source.tercCode()).code();

    log.debug("Tool findAdjacentUnits invoked for tercCode={}, level={}", source.tercCode(), source.level());

    List<TercAdjacentUnitInfo> adjacent = tercSpatialRepository.findAdjacentUnits(
        paddedCode,
        source.level(),
        year,
        MAX_RESULTS_LIMIT
    );

    List<TercAdjacentUnitDto> units = adjacent.stream()
        .limit(MAX_RESULTS_LIMIT)
        .map(item -> new TercAdjacentUnitDto(
            item.tercCode(),
            item.name(),
            item.type(),
            item.voivodeship(),
            item.district()
        ))
        .toList();

    return new TercAdjacentUnitsDto(
        source.tercCode(),
        source.name(),
        source.level().getPolishName(),
        units.size(),
        units
    );
  }

  private static String longListNote(int count) {
    if (count <= MAX_LISTED_UNITS) {
      return null;
    }
    return "W odpowiedzi wymień TYLKO " + MAX_LISTED_UNITS + " pierwszych jednostek (najbliższych), każdą w jednej linii: nazwa (kod TERC), odległość. "
        + "Napisz, że wszystkich jest " + (count == MAX_RESULTS_LIMIT ? "co najmniej " : "") + count + ". Nie wypisuj pozostałych.";
  }

  private void validateRadiusKm(double radiusKm) {
    if (!Double.isFinite(radiusKm) || radiusKm <= 0.0) {
      throw new IllegalArgumentException(
          "Promień wyszukiwania (radiusKm) musi być skończoną liczbą dodatnią z przedziału (0, " + MAX_RADIUS_KM + "] km."
      );
    }
    if (radiusKm > MAX_RADIUS_KM) {
      throw new IllegalArgumentException(
          "Promień wyszukiwania (radiusKm=" + radiusKm + " km) przekracza dozwolony limit bezpieczeństwa " + MAX_RADIUS_KM + " km."
      );
    }
  }

  private TercUnitSpatialInfo resolveUnitWithGeometryOrThrow(String rawTercCode, int year) {
    TercUnitSpatialInfo info = resolveUnitOrThrow(rawTercCode, year);
    if (!info.hasGeometry()) {
      throw new IllegalArgumentException(String.format(
          "Jednostka TERC %s (%s, %s) nie posiada geometrii granic w PostGIS. "
              + "Dla dzielnic lub części gminy użyj 7-cyfrowego kodu nadrzędnej gminy.",
          info.tercCode(), info.name(), info.type()
      ));
    }
    return info;
  }

  private TercUnitSpatialInfo resolveUnitOrThrow(String rawTercCode, int year) {
    TercCode parsed = parseTercCode(rawTercCode);
    String trimmed = parsed.toString();

    if (trimmed.length() == 6) {
      Set<TercEntity> matched = tercRepository.matchByCode(trimmed, year);
      TercCode resolvedCode = matched.stream()
          .map(TercEntity::getCode)
          .min(Comparator.comparing(TercCode::toString))
          .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono jednostki TERC o kodzie: " + trimmed));
      parsed = resolvedCode;
    }

    String finalTrimmed = parsed.toString();
    return tercSpatialRepository.findUnitDetails(parsed.code(), year)
        .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono jednostki TERC o kodzie: " + finalTrimmed));
  }

  private TercCode parseTercCode(String rawTercCode) {
    if (rawTercCode == null || rawTercCode.isBlank()) {
      throw new IllegalArgumentException("Kod TERC (tercCode) nie może być pusty.");
    }
    try {
      return new TercCode(rawTercCode);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "Nieprawidłowy kod TERC '" + rawTercCode + "'. Dozwolone są wyłącznie cyfry (2, 4 lub 7 znaków).", e
      );
    }
  }

  private int resolveLatestYear() {
    Year currentYear = Year.now();
    if (tercYearRepository.existsById(currentYear)) {
      return currentYear.getValue();
    }
    List<Year> allYears = tercYearRepository.findAllYearsOrdered();
    if (!allYears.isEmpty()) {
      return allYears.get(allYears.size() - 1).getValue();
    }
    return currentYear.getValue();
  }

  private static double round(double value, int decimals) {
    double factor = Math.pow(10, decimals);
    return Math.round(value * factor) / factor;
  }
}
