package pl.apiraszewski.app.teryt;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.WebApplicationContext;
import pl.apiraszewski.app.teryt.infrastructure.config.OllamaProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OllamaProperties ollamaProperties;

    @Autowired
    @Qualifier("ollamaRestClient")
    private RestClient ollamaRestClient;

    @Test
    void contextLoads() {
        assertNotNull(applicationContext);
        assertNotNull(ollamaRestClient);
        assertEquals("http://localhost:11434", ollamaProperties.getBaseUrl());
        assertEquals("bge-m3", ollamaProperties.getEmbeddingModel());
    }

    @Test
    void postgisAndPgvectorExtensionsShouldBeEnabled() {
        Integer extensionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_extension WHERE extname IN ('postgis', 'vector')",
                Integer.class);
        assertEquals(2, extensionCount);

        Double distance = jdbcTemplate.queryForObject(
                "SELECT '[1,2,3]'::vector <-> '[1,2,4]'::vector",
                Double.class);
        assertEquals(1.0, distance);

        String hnswIndexDef = jdbcTemplate.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'terc_embeddings' AND indexname = 'idx_terc_embeddings_embedding_hnsw'",
                String.class);
        assertNotNull(hnswIndexDef);
        assertEquals(true, hnswIndexDef.contains("USING hnsw") && hnswIndexDef.contains("vector_cosine_ops"));

        String zeroVector1024 = "[" + "0,".repeat(1023) + "1]";
        jdbcTemplate.update(
                "INSERT INTO terc_embeddings (terc_code, content, embedding) VALUES (?, ?, ?::vector)",
                "1465011", "Warszawa, mazowieckie", zeroVector1024);

        Double cosineDistance = jdbcTemplate.queryForObject(
                "SELECT embedding <=> ?::vector FROM terc_embeddings WHERE terc_code = ?",
                Double.class,
                zeroVector1024, "1465011");
        assertEquals(0.0, cosineDistance);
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
