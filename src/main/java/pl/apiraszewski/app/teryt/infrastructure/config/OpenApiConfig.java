package pl.apiraszewski.app.teryt.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  private static final String BASIC_AUTH_SECURITY_SCHEME = "basicAuth";

  @Bean
  public OpenAPI customOpenAPI() {
    return new OpenAPI()
        .info(new Info()
            .title("TERYT API - Krajowy Rejestr Urzędowy Podziału Terytorialnego Kraju")
            .version("1.4.1")
            .description("Kompleksowe API do zarządzania, importu, wyszukiwania, analizy przestrzennej oraz weryfikacji danych z Krajowego Rejestru Urzędowego Podziału Terytorialnego Kraju (TERYT) i rejestrów powiązanych.")
            .contact(new Contact()
                .name("Adrian Piraszewski")
                .email("adrian.piraszewski@gmail.com"))
            .license(new License()
                .name("MIT")
                .url("https://opensource.org/licenses/MIT")))
        .components(new Components()
            .addSecuritySchemes(BASIC_AUTH_SECURITY_SCHEME, new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("basic")
                .description("HTTP Basic Authentication for administrative import endpoints (ROLE: ADMIN)")))
        .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH_SECURITY_SCHEME));
  }
}
