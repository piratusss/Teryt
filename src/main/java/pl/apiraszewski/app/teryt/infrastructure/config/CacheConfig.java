package pl.apiraszewski.app.teryt.infrastructure.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@EnableCaching
@Configuration
public class CacheConfig {

  public static final String CACHE_VOIVODESHIPS = "voivodeships";
  public static final String CACHE_TERC_DETAILS = "tercDetails";
  public static final String CACHE_VOIVODESHIPS_BORDER = "voivodeshipsBorder";
  public static final String CACHE_COUNTRIES = "countries";
  public static final String CACHE_SIMC_CITIES = "simcCities";
  public static final String CACHE_ULIC_STREETS = "ulicStreets";
  public static final String CACHE_TERC_TREE = "tercTree";
  public static final String CACHE_AUTOCOMPLETE = "autocomplete";
  public static final String CACHE_AI_QUERY = "aiQuery";
  public static final String CACHE_DATASETS = "datasets";
  public static final String CACHE_GEOCODING = "geocoding";

  public static final long AI_QUERY_CACHE_MAX_SIZE = 1_000L;
  public static final Duration AI_QUERY_CACHE_TTL = Duration.ofMinutes(15);

  @Bean
  public CacheManager cacheManager() {
    CaffeineCacheManager cacheManager = new CaffeineCacheManager();
    cacheManager.setCacheNames(List.of(
        CACHE_VOIVODESHIPS,
        CACHE_TERC_DETAILS,
        CACHE_VOIVODESHIPS_BORDER,
        CACHE_COUNTRIES,
        CACHE_SIMC_CITIES,
        CACHE_ULIC_STREETS,
        CACHE_TERC_TREE,
        CACHE_AUTOCOMPLETE,
        CACHE_DATASETS
    ));
    cacheManager.setCaffeine(Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterWrite(Duration.ofMinutes(10))
        .recordStats());
    cacheManager.registerCustomCache(
        CACHE_AI_QUERY,
        Caffeine.newBuilder()
            .maximumSize(AI_QUERY_CACHE_MAX_SIZE)
            .expireAfterWrite(AI_QUERY_CACHE_TTL)
            .recordStats()
            .build()
    );
    // Nominatim asks its users to cache results; coordinates of an address rarely change
    cacheManager.registerCustomCache(
        CACHE_GEOCODING,
        Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofDays(1))
            .recordStats()
            .build()
    );
    return cacheManager;
  }
}
