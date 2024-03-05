package pl.apiraszewski.app.teryt.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestTemplate;

@Configuration

public class RestConfig {
    @Profile("local")
    @Bean
    public RestTemplate getRestTemplate() {
        return new RestTemplate();
    }
}
