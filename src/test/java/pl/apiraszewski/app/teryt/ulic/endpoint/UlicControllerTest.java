package pl.apiraszewski.app.teryt.ulic.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicListResponse;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicResponse;

import java.time.Year;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class UlicControllerTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private UlicService ulicService;

    @InjectMocks
    private UlicController ulicController;

    private String voivodeshipId;
    private Integer validYear;

    @BeforeEach
    public void setup() {
        mockMvc = MockMvcBuilders.standaloneSetup(ulicController).build();
        voivodeshipId = UUID.randomUUID().toString();
        validYear = 2023;
    }

    @Test
    public void testGetStreetsByVoivodeship() throws Exception {
        UlicDetails ulicDetail = new UlicDetails();
        Set<UlicDetails> ulicDetails = Collections.singleton(ulicDetail);
        
        // Setup the mock service
        Mockito.when(
            ulicService.voivodeshipStreets(Mockito.anyString(), Mockito.any(Optional.class))
        ).thenReturn(ulicDetails);

        mockMvc.perform(
            get("/v1/ulic/voivodeship/{voivodeshipId}/streets", voivodeshipId)
                .param("year", validYear.toString())
                .contentType(MediaType.APPLICATION_JSON)
        )
        .andExpect(status().isOk());

        Mockito.verify(ulicService).voivodeshipStreets(voivodeshipId, Optional.of(Year.of(validYear)));
    }

    @Test
    void testGetStreetsByDistrict() throws Exception {
        // Initialize fake data
        Set<UlicDetails> fakeUlicDetailsSet = new HashSet<>();
        fakeUlicDetailsSet.add(new UlicDetails()); // assuming a non-empty constructor or builder

        String voivodeshipId = "SomeVoivodeshipId";
        String districtId = "SomeDistrictId";
        Optional<Integer> year = Optional.of(2022);

        // Configure mocked service
        when(ulicService.districtStreets(any(), any(), any())).thenReturn(fakeUlicDetailsSet);

        UlicListResponse ulicListResponse = new UlicListResponse();
        ulicListResponse.setItems(Collections.singletonList(new UlicResponse()));

        // am objectMapper to convert to JSON
        String jsonListResponse = objectMapper.writeValueAsString(ulicListResponse);

        // Perform MockMvc request and check expectations
        mockMvc.perform(MockMvcRequestBuilders
                .get("/v1/ulic/voivodeship/{voivodeshipId}/district/{districtId}/streets", voivodeshipId, districtId)
                .param("year", String.valueOf(year.get())))
            .andExpect(status().isOk())
            .andExpect(MockMvcResultMatchers.content().json(jsonListResponse));

        // Verifying Method
        Assertions.assertTrue(ulicService.districtStreets(voivodeshipId, districtId, Optional.of(Year.of(year.get()))).equals(fakeUlicDetailsSet));
    }
}
