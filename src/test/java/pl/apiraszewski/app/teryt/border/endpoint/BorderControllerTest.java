package pl.apiraszewski.app.teryt.border.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.border.domain.service.BorderService;

import java.time.Year;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class BorderControllerTest extends BaseIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BorderService borderService;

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
                .thenReturn(java.util.Collections.emptyList());

        mockMvc.perform(get("/v1/border/locate?lat=52.2297&lon=21.0122")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
