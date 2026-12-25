package pl.apiraszewski.app.teryt.infrastructure.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Requests rejected by Spring MVC itself must keep their own status instead of ending as 500.
 */
class HttpErrorStatusTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void unknownPathReturns404() throws Exception {
    mockMvc.perform(get("/v1/no-such-endpoint"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(404))
        .andExpect(jsonPath("$.message", notNullValue()))
        .andExpect(jsonPath("$.uuid", notNullValue()));
  }

  @Test
  void unsupportedMethodReturns405WithAllowHeader() throws Exception {
    mockMvc.perform(post("/v1/terc/voivodeships").with(user("admin").roles("ADMIN")))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
        .andExpect(jsonPath("$.code").value(405));
  }

  @Test
  void unsupportedContentTypeReturns415() throws Exception {
    mockMvc.perform(post("/api/ai/query").contentType(MediaType.TEXT_PLAIN).content("1465011"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value(415));
  }

  @Test
  void unsupportedAcceptReturns406() throws Exception {
    mockMvc.perform(get("/v1/search/details?phrase=warszawa").accept(MediaType.APPLICATION_PDF))
        .andExpect(status().isNotAcceptable());
  }

  @Test
  void missingUploadedFileReturns400() throws Exception {
    mockMvc.perform(multipart("/v1/simc/csv/upload").with(user("admin").roles("ADMIN")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(400));
  }
}
