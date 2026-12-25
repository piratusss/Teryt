package pl.apiraszewski.app.teryt.search.domain.service;

import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

  @Test
  void shouldValidateAutocompletePhraseBounds() {
    assertThat(searchService.autocomplete("a", Optional.empty(), 10, "ALL")).isEmpty();
    assertThat(searchService.autocomplete(" ", Optional.empty(), 10, "ALL")).isEmpty();

    org.assertj.core.api.Assertions.assertThatThrownBy(
        () -> searchService.autocomplete("a".repeat(101), Optional.empty(), 10, "ALL")
    ).isInstanceOf(IllegalArgumentException.class);
  }
}
