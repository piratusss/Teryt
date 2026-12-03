package pl.apiraszewski.app.teryt;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TerytApplicationTestIT extends BaseIT {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
        assertNotNull(applicationContext);
    }

    @Test
    void actuatorHealthShouldBePublicAndOtherActuatorEndpointsShouldRequireAdmin() throws Exception {
        MockMvc securedMockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        securedMockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        securedMockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk());
        securedMockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
        securedMockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isUnauthorized());

        securedMockMvc.perform(get("/actuator/metrics").with(user("user").roles("USER")))
                .andExpect(status().isForbidden());
        securedMockMvc.perform(get("/actuator/metrics").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void verifyAddressShouldReturnBadRequestWhenPayloadInvalid() throws Exception {
        mockMvc.perform(post("/v1/verify-address")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teryt\":\"\",\"simc\":\"\",\"houseNumbers\":[]}"))
                .andExpect(status().isBadRequest());

        String longRawAddress = "{\"rawAddress\":\"" + "a".repeat(501) + "\"}";
        mockMvc.perform(post("/v1/verify-address/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(longRawAddress))
                .andExpect(status().isBadRequest());
    }

    @Test
    void borderAndSearchEndpointsShouldReturnBadRequestForInvalidBounds() throws Exception {
        mockMvc.perform(get("/v1/border/locate?lat=999&lon=21"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/border/nearby?lat=52&lon=21&radiusKm=-5"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/terc/search?phrase=a"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/simc/search?phrase=a"))
                .andExpect(status().isBadRequest());
    }
}
