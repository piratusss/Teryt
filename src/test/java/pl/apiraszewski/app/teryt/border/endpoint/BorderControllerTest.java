package pl.apiraszewski.app.teryt.border.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.apiraszewski.app.teryt.border.domain.service.BorderService;
import pl.apiraszewski.app.teryt.border.endpoint.mapper.BorderResponseMapper;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderListResponse;

import java.time.Year;
import java.util.Collections;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class BorderControllerTest {

    private MockMvc mockMvc;

    @Mock
    private BorderService borderService;

    @Mock
    private BorderResponseMapper borderResponseMapper;

    @InjectMocks
    private BorderController borderController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(borderController).build();
    }

    /**
     * Unit test for getFindBorder method of BorderController.
     * Scenario: Border exists for given year and tercCode.
     * Expected: HTTP status 200 (OK)
     */
    @Test
    public void testBorderFound() throws Exception {

        // Arrange - mock the service method
        when(borderService.findByTercCode(
                "01234567", Optional.ofNullable(null)))
                .thenReturn("01234567");

        // Act and Assert
        mockMvc.perform(get("/v1/border/01234567/find")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    /**
     * Unit test for getFindBorder method of BorderController.
     * Scenario: Border does not exist for given year and tercCode.
     * Expected: HTTP status 404 (Not Found)
     */
    @Test
    public void testBorderNotFound() throws Exception {

        // Arrange - mock the service method
        when(borderService.findByTercCode(
                "non-existent", Optional.ofNullable(Year.of(2000))))
                .thenReturn(null);

        // Act and Assert
        mockMvc.perform(get("/v1/border/non-existent/find?year=2000")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testLocateByCoordinates() throws Exception {
        when(borderService.findByCoordinates(52.2297, 21.0122))
                .thenReturn(Collections.emptyList());
        when(borderResponseMapper.mapBorderToBorderListResponse(any(java.util.Collection.class)))
                .thenReturn(new BorderListResponse());

        mockMvc.perform(get("/v1/border/locate?lat=52.2297&lon=21.0122")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    public void testNearbyBorders() throws Exception {
        when(borderService.findNearby(52.2297, 21.0122, 10.0, 10))
                .thenReturn(Collections.emptyList());
        when(borderResponseMapper.mapBorderToBorderListResponse(any(java.util.Collection.class)))
                .thenReturn(new BorderListResponse());

        mockMvc.perform(get("/v1/border/nearby?lat=52.2297&lon=21.0122&radiusKm=10.0&limit=10")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
