package pl.apiraszewski.app.teryt.ai.tool;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.ai.tool.model.DatasetDto;
import pl.apiraszewski.app.teryt.ai.tool.model.LocalityDto;
import pl.apiraszewski.app.teryt.ai.tool.model.NearbyAddressesDto;
import pl.apiraszewski.app.teryt.ai.tool.model.PostalCodeDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RecordVersionDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RegisterChangeDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RegisterResultDto;
import pl.apiraszewski.app.teryt.ai.tool.model.StreetDto;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.domain.service.CountryService;
import pl.apiraszewski.app.teryt.dataset.domain.service.DatasetService;
import pl.apiraszewski.app.teryt.history.domain.model.ChangeType;
import pl.apiraszewski.app.teryt.history.domain.model.RecordHistory;
import pl.apiraszewski.app.teryt.history.domain.model.RecordVersion;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.history.domain.model.RegisterChange;
import pl.apiraszewski.app.teryt.history.domain.service.RegisterHistoryService;
import pl.apiraszewski.app.teryt.search.domain.model.FoundRecords;
import pl.apiraszewski.app.teryt.search.domain.model.LocalityMatch;
import pl.apiraszewski.app.teryt.search.domain.model.PostalCodeLocality;
import pl.apiraszewski.app.teryt.search.domain.model.RegisterArea;
import pl.apiraszewski.app.teryt.search.domain.model.StreetMatch;
import pl.apiraszewski.app.teryt.search.domain.service.RegisterLookupService;
import pl.apiraszewski.app.teryt.simc.domain.enums.SimcLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.verification.domain.model.ReverseGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressGeocodingService;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Deterministic {@code @Tool} methods over localities (SIMC), streets (ULIC), postal codes, countries, PRG addresses and
 * the data sets themselves. Codes are returned only in fields that the output guardrail knows.
 */
@Component
@RequiredArgsConstructor
public class RegisterTools {

  public static final int MAX_LOCALITIES = 10;
  public static final int MAX_STREETS = 20;
  public static final int MAX_POSTAL_CODES = 20;
  public static final int MAX_COUNTRIES = 10;
  public static final int MAX_CHANGES = 10;
  public static final int MAX_ADDRESSES = 10;
  private static final double DEFAULT_RADIUS_M = 200.0;
  private static final String DATA_OWNERS = "GUS to Główny Urząd Statystyczny, GUGiK to Główny Urząd Geodezji i Kartografii, "
      + "PRG to Państwowy Rejestr Granic, a PRNG to Państwowy Rejestr Nazw Geograficznych.";

  private final RegisterLookupService lookupService;
  private final RegisterHistoryService historyService;
  private final CountryService countryService;
  private final AddressGeocodingService geocodingService;
  private final DatasetService datasetService;
  private final TercService tercService;

  @Tool(
      name = "searchLocalities",
      description = "Szuka miejscowości w rejestrze SIMC po nazwie: miast, wsi, osad, przysiółków i ich części. Zwraca symbol SIMC, rodzaj, "
          + "gminę z kodem TERC, powiat, województwo i współrzędne oraz total, czyli liczbę wszystkich pasujących miejscowości. "
          + "Użyj go do pytań o wsie i miejscowości, o to, ile ich ma daną nazwę, i zawsze przed szukaniem ulic lub kodów pocztowych miejscowości."
  )
  public RegisterResultDto<LocalityDto> searchLocalities(
      @ToolParam(description = "Nazwa miejscowości w mianowniku, bez rodzaju, np. 'Nowa Wieś'.") String name,
      @ToolParam(required = false, description = "Kod TERC województwa, powiatu lub gminy, do której ograniczyć szukanie. Pomiń dla całej Polski.")
      String tercCode
  ) {
    return toResult(lookupService.findLocalities(name, new RegisterArea(tercCode, null), MAX_LOCALITIES), RegisterTools::toLocality);
  }

  @Tool(
      name = "searchStreets",
      description = "Szuka ulic, placów i alei w rejestrze ULIC. Podaj nazwę ulicy, aby znaleźć miejscowości, w których jest, albo simcCode "
          + "bez nazwy, aby dostać ulice miejscowości. total to liczba pasujących ulic, a nie miejscowości: jedna miejscowość może mieć dwie ulice o tej samej nazwie. Nie sprawdza numerów domów: do tego jest verifyAddress."
  )
  public RegisterResultDto<StreetDto> searchStreets(
      @ToolParam(required = false, description = "Nazwa ulicy bez 'ul.', np. 'Marszałkowska' lub '3 Maja'.") String name,
      @ToolParam(required = false, description = "Symbol SIMC miejscowości z wyniku searchLocalities.") String simcCode,
      @ToolParam(required = false, description = "Kod TERC województwa, powiatu lub gminy.") String tercCode
  ) {
    FoundRecords<StreetMatch> found = lookupService.findStreets(name, streetArea(tercCode, simcCode), MAX_STREETS);
    if (found.total() == 0 && StringUtils.isNotBlank(name)) {
      return new RegisterResultDto<>(0L, "Nie ma tu ulicy o tej nazwie. Jeśli pytanie dotyczy wszystkich ulic miejscowości lub gminy, "
          + "wywołaj searchStreets jeszcze raz bez name, tylko z simcCode albo tercCode.", List.of());
    }
    return toResult(found, street -> new StreetDto(street.ulicCode(), street.street(), street.city(), street.simcCode(), street.tercCode(),
        street.commune(), street.voivodeship()));
  }

  @Tool(
      name = "findPostalCodes",
      description = "Kody pocztowe. Podaj postalCode, aby dostać miejscowości i ulice z tym kodem, albo simcCode (i opcjonalnie ulicCode), "
          + "aby dostać kody miejscowości lub ulicy. Kodu pocztowego nigdy nie podawaj z pamięci."
  )
  public RegisterResultDto<PostalCodeDto> findPostalCodes(
      @ToolParam(required = false, description = "Kod pocztowy w postaci 00-000.") String postalCode,
      @ToolParam(required = false, description = "Symbol SIMC miejscowości z wyniku searchLocalities.") String simcCode,
      @ToolParam(required = false, description = "Symbol ULIC ulicy z wyniku searchStreets.") String ulicCode
  ) {
    if (StringUtils.isBlank(postalCode)) {
      return toResult(lookupService.findPostalCodes(simcCode, ulicCode, MAX_POSTAL_CODES),
          code -> new PostalCodeDto(code, null, null, null, null, null, null, null, null));
    }
    String code = postalCode.trim();
    FoundRecords<PostalCodeLocality> found = lookupService.findPostalCodeLocalities(code, MAX_POSTAL_CODES);
    List<String> streets = found.total() == 1 && found.items().getFirst().simcCode() != null
        ? lookupService.findPostalCodeStreets(code, found.items().getFirst().simcCode(), MAX_STREETS) : List.of();
    RegisterResultDto<PostalCodeDto> result = toResult(found, locality -> new PostalCodeDto(code, locality.city(), locality.simcCode(), locality.tercCode(), locality.commune(),
        locality.voivodeship(), locality.streets(), streets.isEmpty() ? null : streets, locality.year()));
    boolean moreStreets = !streets.isEmpty() && found.items().getFirst().streets() > streets.size();
    return moreStreets
        ? new RegisterResultDto<>(result.total(), "Lista streets to tylko " + streets.size() + " pierwszych z streetCount ulic. Napisz o tym.", result.items())
        : result;
  }

  @Tool(
      name = "searchCountries",
      description = "Szuka państwa po polskiej lub angielskiej nazwie albo po kodzie ISO. Zwraca kody ISO: numeryczny, alpha2 i alpha3."
  )
  public RegisterResultDto<CountryDetails> searchCountries(
      @ToolParam(description = "Nazwa państwa w mianowniku albo kod ISO, np. 'Niemcy', 'Germany', 'DE' lub '276'.") String query
  ) {
    String phrase = plain(query);
    if (phrase.length() < 2 || phrase.length() > RegisterLookupService.MAX_PHRASE_LENGTH) {
      throw new IllegalArgumentException("Nazwa lub kod państwa musi mieć od 2 do " + RegisterLookupService.MAX_PHRASE_LENGTH + " znaków.");
    }
    List<CountryDetails> countries = countryService.getAllCountry();
    List<CountryDetails> matching = countries.stream()
        .filter(country -> fields(country).anyMatch(phrase::equals))
        .toList();
    if (matching.isEmpty()) {
      matching = countries.stream()
          .filter(country -> plain(country.getPolishName()).contains(phrase) || plain(country.getEnglishName()).contains(phrase))
          .toList();
    }
    return toResult(new FoundRecords<>(matching.size(), matching.stream().limit(MAX_COUNTRIES).toList()), Function.identity());
  }

  @Tool(
      name = "getRegisterHistory",
      description = "Zwraca wersje miejscowości (SIMC) albo ulicy (ULIC) w kolejnych latach: zmiany nazwy, rodzaju i gminy. "
          + "Historia jednostek TERC jest w getUnitHistory."
  )
  public RegisterResultDto<RecordVersionDto> getRegisterHistory(
      @ToolParam(description = "Symbol SIMC miejscowości, także nieaktualny.") String simcCode,
      @ToolParam(required = false, description = "Symbol ULIC ulicy w tej miejscowości; pomiń, aby dostać historię miejscowości.") String ulicCode
  ) {
    boolean street = StringUtils.isNotBlank(ulicCode);
    Optional<RecordHistory> found = street ? historyService.findUlic(ulicCode.trim(), simcCode) : historyService.findSimc(simcCode);
    RecordHistory history = found.orElseThrow(() -> new IllegalArgumentException("Nie znaleziono wpisu o podanym symbolu."));
    Map<String, String> communes = lookupService.findCommuneNames(history.versions().stream().map(RecordVersion::tercCode).collect(Collectors.toSet()));
    Map<String, String> localities = street ? lookupService.findLocalityNames(Set.of(simcCode.trim())) : Map.of();
    int firstYear = history.versions().getFirst().yearFrom();
    return new RegisterResultDto<>((long) history.versions().size(),
        (history.current() ? "Wpis jest aktualny." : "Wpis jest nieaktualny.") + " Rok " + firstYear
            + " to pierwszy rok w danych, w którym jest ten wpis, a niekoniecznie rok jego powstania.",
        history.versions().stream()
            .map(version -> new RecordVersionDto(street ? version.simc() : version.code(), street ? localities.get(version.simc()) : null,
                street ? version.code() : null, version.name(), kind(history.register(), version.type()), version.tercCode(),
                communes.get(version.tercCode()), version.yearFrom(), version.yearTo()))
            .toList());
  }

  @Tool(
      name = "findRegisterChanges",
      description = "Zwraca różnice rejestru TERC, SIMC lub ULIC między dwoma latami: dodane, usunięte, przemianowane i zmienione wpisy. "
          + "Użyj go do pytań o nowe lub zlikwidowane ulice, miejscowości i jednostki."
  )
  public RegisterResultDto<RegisterChangeDto> findRegisterChanges(
      @ToolParam(description = "TERC (jednostki), SIMC (miejscowości) albo ULIC (ulice).") String register,
      @ToolParam(required = false, description = "ADDED (dodane), REMOVED (usunięte), RENAMED (nowa nazwa) albo MODIFIED (inna zmiana). Pomiń dla wszystkich.")
      String change,
      @ToolParam(required = false, description = "Nazwa albo 2-cyfrowy kod TERC województwa, np. 'opolskie'. Pomiń tylko wtedy, gdy pytanie dotyczy całej Polski.") String voivodeship,
      @ToolParam(required = false, description = "Wcześniejszy rok. Pomiń, gdy użytkownik podał jeden rok: dane nie mają każdego roku, a narzędzie samo wybierze poprzedni.") Integer fromYear,
      @ToolParam(required = false, description = "Późniejszy rok; pomiń dla najnowszego.") Integer toYear
  ) {
    Register chosen = ToolParameters.parseEnum(Register.class, register, "register");
    ChangeType type = StringUtils.isBlank(change) ? null : ToolParameters.parseEnum(ChangeType.class, change, "change");
    Slice<RegisterChange> changes = historyService.findChanges(chosen, Optional.ofNullable(fromYear), Optional.ofNullable(toYear),
        findVoivodeship(voivodeship), type, PageRequest.of(0, MAX_CHANGES));
    String note = changes.hasNext() ? "To tylko " + MAX_CHANGES + " pierwszych zmian. Napisz, że jest ich więcej, i nie podawaj ich liczby." : null;
    return new RegisterResultDto<>(changes.hasNext() ? null : (long) changes.getNumberOfElements(), note,
        toChanges(chosen, changes.getContent()));
  }

  @Tool(
      name = "findAddressesNear",
      description = "Zwraca najbliższe urzędowe adresy (PRG) wokół punktu i gminę, w której leży punkt. "
          + "Współrzędne adresu lub miejscowości weź z verifyAddress albo searchLocalities."
  )
  public NearbyAddressesDto findAddressesNear(
      @ToolParam(description = "Szerokość geograficzna WGS84, np. 52.2297.") double latitude,
      @ToolParam(description = "Długość geograficzna WGS84, np. 21.0122.") double longitude,
      @ToolParam(required = false, description = "Promień w metrach, najwyżej 1000; domyślnie 200.") Double radiusM
  ) {
    ReverseGeocodingResult result = geocodingService.reverse(latitude, longitude, radiusM == null ? DEFAULT_RADIUS_M : radiusM, MAX_ADDRESSES);
    ReverseGeocodingResult.Commune commune = result.commune();
    if (commune == null) {
      return new NearbyAddressesDto(null, null, null, null, "Punkt leży poza granicami Polski.", List.of());
    }
    String note = result.addressesChecked() ? null : "Brak danych adresowych dla tego województwa. Nie twierdź, że w okolicy nie ma adresów.";
    return new NearbyAddressesDto(commune.tercCode(), commune.name(), commune.district(), commune.voivodeship(), note, result.addresses().stream()
        .map(address -> new NearbyAddressesDto.Address(address.cityName(), address.streetName(), address.houseNumber(), address.postalCode(),
            address.distanceM()))
        .toList());
  }

  @Tool(
      name = "getDatasets",
      description = "Zwraca zbiory danych tej aplikacji: źródło, datę, dostępne lata i liczbę rekordów. Użyj go do pytań o to, skąd są dane i jak są aktualne."
  )
  public RegisterResultDto<DatasetDto> getDatasets() {
    List<DatasetDto> datasets = datasetService.findAll().stream()
        .map(item -> new DatasetDto(item.name(), item.source(), Objects.toString(item.sourceDate(), null), item.years(), item.records()))
        .toList();
    return new RegisterResultDto<>((long) datasets.size(), DATA_OWNERS, datasets);
  }

  /** Finds a locality by its symbol; used without the model for a question that is only a number. */
  public Optional<LocalityDto> findLocality(String simcCode) {
    return lookupService.findLocality(simcCode).map(RegisterTools::toLocality);
  }

  /** Both codes have 7 digits and small models mix them up, so an unknown SIMC symbol counts as the TERC code of a commune. */
  private RegisterArea streetArea(String tercCode, String simcCode) {
    RegisterArea area = new RegisterArea(tercCode, simcCode);
    boolean mixedUp = area.simcCode() != null && area.tercCode() == null && lookupService.findLocality(area.simcCode()).isEmpty();
    return mixedUp ? new RegisterArea(area.simcCode(), null) : area;
  }

  /** Small models often leave out a code that they would have to look up first, so the name works as well. */
  private String findVoivodeship(String nameOrCode) {
    String wanted = plain(nameOrCode).replace("wojewodztwo", "").trim();
    if (wanted.isEmpty()) {
      return null;
    }
    return tercService.voivodeships(Optional.empty()).stream()
        .filter(unit -> wanted.equals(unit.code().toString()) || wanted.equals(plain(unit.name())))
        .map(unit -> unit.code().toString())
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Nie ma województwa: " + nameOrCode));
  }

  private static <S, T> RegisterResultDto<T> toResult(FoundRecords<S> found, Function<S, T> mapper) {
    String note = null;
    if (found.total() == 0) {
      note = "Nic nie znaleziono. Powiedz o tym użytkownikowi i nie podawaj danych z pamięci.";
    } else if (found.total() > found.items().size()) {
      note = "Pokazano " + found.items().size() + " pierwszych z " + found.total() + ". Podaj łączną liczbę i napisz, że to tylko część. "
          + "Kolejność wynika z kodów, więc nie wyciągaj z tej części wniosków o całości.";
    }
    return new RegisterResultDto<>(found.total(), note, found.items().stream().map(mapper).toList());
  }

  private static LocalityDto toLocality(LocalityMatch match) {
    return new LocalityDto(match.simcCode(), match.name(), match.kind(), match.mainLocality(), match.tercCode(), match.commune(),
        match.district(), match.voivodeship(), match.latitude(), match.longitude());
  }

  /** Adds names to codes, because without them the model makes the names up. */
  private List<RegisterChangeDto> toChanges(Register register, List<RegisterChange> changes) {
    Map<String, String> communes = register == Register.TERC ? Map.of() : lookupService.findCommuneNames(changes.stream()
        .flatMap(item -> Stream.of(item.before(), item.after())).filter(Objects::nonNull)
        .map(RegisterChange.State::tercCode).collect(Collectors.toSet()));
    Map<String, String> localities = register == Register.ULIC
        ? lookupService.findLocalityNames(changes.stream().map(RegisterChange::simc).collect(Collectors.toSet()))
        : Map.of();
    return changes.stream()
        .map(item -> new RegisterChangeDto(item.change().name(),
            register == Register.SIMC ? item.code() : item.simc(),
            register == Register.ULIC ? localities.get(item.simc()) : null,
            register == Register.ULIC ? item.code() : null,
            toState(register, item.before(), communes), toState(register, item.after(), communes)))
        .toList();
  }

  private static RegisterChangeDto.State toState(Register register, RegisterChange.State state, Map<String, String> communes) {
    return state == null ? null
        : new RegisterChangeDto.State(state.name(), kind(register, state.type()), state.tercCode(), communes.get(state.tercCode()));
  }

  /** SIMC keeps the kind of a locality as a number. */
  private static String kind(Register register, String type) {
    if (register != Register.SIMC || !StringUtils.isNumeric(type)) {
      return type;
    }
    return SimcLevel.parseByCode(Integer.parseInt(type)).map(SimcLevel::getName).orElse(type);
  }

  private static Stream<String> fields(CountryDetails country) {
    return Stream.of(country.getCode(), country.getAlpha2(), country.getAlpha3(), country.getPolishName(), country.getEnglishName())
        .map(RegisterTools::plain);
  }

  private static String plain(String text) {
    return StringUtils.stripAccents(StringUtils.trimToEmpty(text)).toLowerCase(Locale.ROOT);
  }
}
