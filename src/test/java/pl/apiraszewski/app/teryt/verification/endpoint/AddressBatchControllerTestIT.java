package pl.apiraszewski.app.teryt.verification.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AddressBatchControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

  private final MockMultipartFile file = new MockMultipartFile("file", "a.csv", "text/csv", "miasto;x\nŁódź;1\n".getBytes(StandardCharsets.UTF_8));

  @Test
  void requiresAdmin() throws Exception {
    mockMvc.perform(multipart("/api/admin/addresses/verify").file(file)).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin/addresses/verify/result/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
  }

  @Test
  void rejectsFileWithoutAddressesAndUnknownJob() throws Exception {
    mockMvc.perform(multipart("/api/admin/addresses/verify").file(file).with(ADMIN)).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/admin/addresses/verify/status/" + UUID.randomUUID()).with(ADMIN)).andExpect(status().isNotFound());
    mockMvc.perform(get("/api/admin/addresses/verify/result/" + UUID.randomUUID()).with(ADMIN)).andExpect(status().isNotFound());
  }
}
