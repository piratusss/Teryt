package pl.apiraszewski.app.teryt.search.domain.service;

import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;

import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

  @Mock
  private TercService tercService;

  @Mock
  private SimcService simcService;

  @Mock
  private pl.apiraszewski.app.teryt.ulic.domain.service.UlicService ulicService;

  private SearchService searchService;

  @BeforeEach
  void setUp() {
    searchService = new SearchService(tercService, simcService, ulicService);
  }

  @Test
  void shouldSearchWithPathAndResolveNamesInBatch() {
    // Given
    String phrase = "Warszawa";
    Optional<Year> yearOpt = Optional.of(Year.of(2024));

    TercCode tercCode = new TercCode("1465011");
    TercDetails tercDetails = new TercDetails(tercCode, "Warszawa", TercLevel.COMMUNE_AS_CAPITAL);
    when(tercService.search(eq(Optional.of(phrase)), eq(yearOpt), any())).thenReturn(new SliceImpl<>(List.of(tercDetails)));

    SimcDetails simcDetails = SimcDetails.builder()
        .code("1465011")
        .symbol("0918123")
        .symbolPod("0918123")
        .name("Warszawa")
        .rm("01")
        .build();
    when(simcService.search(eq(Optional.of(phrase)), eq(yearOpt), eq(false), any())).thenReturn(new SliceImpl<>(List.of(simcDetails)));

    when(tercService.getNamesByTercCodes(any(), eq(yearOpt))).thenReturn(Map.of(
        "14", "MAZOWIECKIE",
        "1465", "Warszawa",
        "1465011", "Warszawa"
    ));

    // When
    List<SearchItem> result = searchService.searchWithPath(Optional.of(phrase), Optional.of(2024), false, false, PageRequest.of(0, 10)).getContent();

    // Then
    assertThat(result).hasSize(2);

    SearchItem tercItem = result.get(0);
    assertThat(tercItem.source()).isEqualTo("TERC");
    assertThat(tercItem.voivodeshipName()).isEqualTo("MAZOWIECKIE");
    assertThat(tercItem.districtName()).isEqualTo("Warszawa");
    assertThat(tercItem.communeName()).isEqualTo("Warszawa");

    SearchItem simcItem = result.get(1);
    assertThat(simcItem.source()).isEqualTo("SIMC");
    assertThat(simcItem.codeSimc()).isEqualTo("0918123");
    assertThat(simcItem.voivodeshipName()).isEqualTo("MAZOWIECKIE");
    assertThat(simcItem.districtName()).isEqualTo("Warszawa");
    assertThat(simcItem.communeName()).isEqualTo("Warszawa");

    // Verify batch call was made
    verify(tercService).getNamesByTercCodes(any(), eq(yearOpt));
  }

  @Test
  void shouldReturnAutocompleteSuggestions() {
    // Given
    String phrase = "Warsz";
    when(tercService.autocompleteByName(eq(phrase), any(), eq(10))).thenReturn(List.of());
    when(simcService.autocompleteByName(eq(phrase), any(), eq(10))).thenReturn(List.of());
    when(ulicService.autocompleteByName(eq(phrase), any(), eq(10))).thenReturn(List.of());

    // When
    var result = searchService.autocomplete(phrase, Optional.of(2024), 10, "ALL");

    // Then
    assertThat(result).isNotNull();
    assertThat(result).isEmpty();
  }

  @ParameterizedTest(name = "limit {3}: {0} TERC, {1} SIMC, {2} ULIC")
  @CsvSource({
      "10, 10, 10, 10, 4, 3, 3",
      "10, 1,  0,  10, 9, 1, 0",
      "0,  10, 2,  10, 0, 8, 2",
      "10, 10, 10, 2,  1, 1, 0",
      "2,  1,  1,  10, 2, 1, 1"
  })
  void shouldShareAutocompleteLimitBetweenRegisters(int terc, int simc, int ulic, int limit, int units, int cities, int streets) {
    when(tercService.autocompleteByName(eq("wa"), any(), eq(limit))).thenReturn(repeat(limit, terc, SearchServiceTest::unit));
    when(simcService.autocompleteByName(eq("wa"), any(), eq(limit))).thenReturn(repeat(limit, simc, SearchServiceTest::city));
    when(ulicService.autocompleteByName(eq("wa"), any(), eq(limit))).thenReturn(repeat(limit, ulic, SearchServiceTest::street));

    var result = searchService.autocomplete("wa", Optional.empty(), limit, "ALL");

    assertThat(result.stream().filter(item -> item.ulicCode() != null)).hasSize(streets);
    assertThat(result.stream().filter(item -> item.simcCode() != null && item.ulicCode() == null)).hasSize(cities);
    assertThat(result.stream().filter(item -> item.simcCode() == null)).hasSize(units);
  }

  private static <T> List<T> repeat(int limit, int count, Supplier<T> item) {
    return Stream.generate(item).limit(Math.min(limit, count)).toList();
  }

  private static TercEntity unit() {
    TercEntity unit = new TercEntity();
    unit.setCode(new TercCode("1465011"));
    unit.setName("Warszawa");
    unit.setType(TercLevel.COMMUNE_AS_CAPITAL.getName());
    return unit;
  }

  private static SimcEntity city() {
    SimcEntity city = new SimcEntity();
    city.setCode("1465011");
    city.setSymbol("0918123");
    city.setName("Warszawa");
    return city;
  }

  private static UlicEntity street() {
    UlicEntity street = new UlicEntity();
    street.setCode("1465108");
    street.setSym("0919810");
    street.setSymUl("23418");
    street.setName1("Warecka");
    return street;
  }

  @Test
  void shouldValidateAutocompletePhraseBounds() {
    assertThat(searchService.autocomplete("a", Optional.empty(), 10, "ALL")).isEmpty();
    assertThat(searchService.autocomplete(" ", Optional.empty(), 10, "ALL")).isEmpty();

    org.assertj.core.api.Assertions.assertThatThrownBy(
        () -> searchService.autocomplete("a".repeat(101), Optional.empty(), 10, "ALL")
    ).isInstanceOf(IllegalArgumentException.class);
  }
}
