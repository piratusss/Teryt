package pl.apiraszewski.app.teryt.infrastructure.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;

import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@EnableCaching
@Configuration
public class CacheConfig {

  @Bean
  public CacheStore<Set<TercDetails>> voivodeshipsCache() {
    return new CacheStore<>(10, TimeUnit.MINUTES);
  }

  @Bean
  public CacheStore<TercDetails> tercDetailsCache() {
    return new CacheStore<>(10, TimeUnit.MINUTES);
  }

  @Bean
  public CacheStore<Year> yearCache() {
    return new CacheStore<>(10, TimeUnit.MINUTES);
  }

  @Bean
  public CacheStore<List<Border>> voivodeshipsBorderCache() {
    return new CacheStore<>(10, TimeUnit.MINUTES);
  }

}
