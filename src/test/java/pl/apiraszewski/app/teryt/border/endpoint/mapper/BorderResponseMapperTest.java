package pl.apiraszewski.app.teryt.border.endpoint.mapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderResponse;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BorderResponseMapperTest {

  private static final String GEOMETRY = "{\"type\":\"Point\",\"coordinates\":[[15.0,51.0],[17.0,52.0]]}";

  @Mock
  private TercService tercService;

  /** A voivodeship has over 300 communes, so a query for each of them took about a second. */
  @Test
  void namesOfAllBordersAreReadWithOneQuery() {
    when(tercService.getNamesByTercCodes(anyCollection(), eq(Optional.empty()))).thenReturn(Map.of(
        "02", "DOLNOŚLĄSKIE", "0201", "bolesławiecki", "0201011", "Bolesławiec"));

    List<BorderResponse> features = new BorderResponseMapper(new ObjectMapper(), tercService).mapBorderToBorderListResponse(List.of(
        new Border(GEOMETRY, new TercCode("0201011")),
        new Border(GEOMETRY, new TercCode("0201")),
        new Border(GEOMETRY, new TercCode("02")),
        new Border(GEOMETRY, new TercCode("0299011")))).getFeatures();

    assertNames(features.get(0), "Bolesławiec", "bolesławiecki", "DOLNOŚLĄSKIE");
    assertNames(features.get(1), "bolesławiecki", "bolesławiecki", "DOLNOŚLĄSKIE");
    assertNames(features.get(2), "DOLNOŚLĄSKIE", "", "DOLNOŚLĄSKIE");
    // a unit that no longer exists has no names at all
    assertNames(features.get(3), "", "", "");
    verify(tercService).getNamesByTercCodes(anyCollection(), eq(Optional.empty()));
    verifyNoMoreInteractions(tercService);
  }

  private static void assertNames(BorderResponse feature, String name, String district, String voivodeship) {
    assertEquals(name, feature.getProperties().get("tercName"));
    assertEquals(district, feature.getProperties().get("tercDisName"));
    assertEquals(voivodeship, feature.getProperties().get("tercVoiName"));
  }
}
