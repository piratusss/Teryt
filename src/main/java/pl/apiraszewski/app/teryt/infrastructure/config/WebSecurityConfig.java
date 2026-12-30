package pl.apiraszewski.app.teryt.infrastructure.config;

import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.CrossOriginOpenerPolicyHeaderWriter.CrossOriginOpenerPolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import pl.apiraszewski.app.teryt.infrastructure.security.McpApiKeyAuthenticationFilter;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(McpSecurityProperties.class)
public class WebSecurityConfig {

  /** The demo pages keep their styles inline, load Leaflet from unpkg.com and map tiles from OpenStreetMap. */
  static final String CONTENT_SECURITY_POLICY = "default-src 'self'; "
      + "script-src 'self' https://unpkg.com; "
      + "style-src 'self' 'unsafe-inline' https://unpkg.com; "
      + "img-src 'self' data: https://unpkg.com https://*.tile.openstreetmap.org; "
      + "object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

  private static final String[] ADMIN_PATHS = {
      "/v1/*/csv/**", "/v1/*/import/**", "/v2/*/csv/**", "/v2/*/import/**", "/api/admin/**", "/actuator/**"
  };

  // CSRF protection is disabled because this is a stateless REST API without cookie sessions
  // and a browser cannot send a remembered Basic login from another site: corsConfigurationSource rejects such admin requests
  @SuppressWarnings("java:S4502")
  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http, McpSecurityProperties mcpSecurityProperties) throws Exception {
    return http
        .csrf(AbstractHttpConfigurer::disable)
        .headers(headers -> headers
            .contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_SECURITY_POLICY))
            .crossOriginOpenerPolicy(policy -> policy.policy(CrossOriginOpenerPolicy.SAME_ORIGIN))
            .permissionsPolicyHeader(permissions -> permissions.policy("camera=(), geolocation=(), microphone=()"))
            .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(new McpApiKeyAuthenticationFilter(mcpSecurityProperties), BasicAuthenticationFilter.class)
        .authorizeHttpRequests(auth -> auth
            // Data import and admin endpoints require ADMIN role
            .requestMatchers("/v1/*/csv/**", "/v1/*/import/**", "/v2/*/csv/**", "/v2/*/import/**", "/api/admin/**").hasRole("ADMIN")
            // MCP Server endpoints require ADMIN role or configured MCP API key (strictly separated from public /api/ai/query)
            .requestMatchers("/mcp", "/mcp/**").hasAnyRole("ADMIN", "MCP_CLIENT")
            // Public static frontend demo resources
            .requestMatchers("/", "/index.html", "/index.js", "/demo-recordings.json", "/ai-map.html", "/ai-map.js").permitAll()
            // Public read access to API
            .requestMatchers(HttpMethod.GET, "/v1/**", "/v2/**").permitAll()
            // Public address verification and spatial AI query endpoints
            .requestMatchers(HttpMethod.POST, "/v1/verify-address/**", "/v2/verify-address/**", "/api/ai/query").permitAll()
            // Swagger and OpenAPI documentation
            .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
            // Public Actuator health/info endpoints; other actuator endpoints require ADMIN role
            .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
            .requestMatchers("/actuator/**").hasRole("ADMIN")
            // Default to authenticated
            .anyRequest().authenticated()
        )
        .httpBasic(Customizer.withDefaults())
        .build();
  }

  // CORS is enabled with allowCredentials=false for open public API read access
  @SuppressWarnings("java:S5122")
  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(List.of("*"));
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
    configuration.setAllowedHeaders(List.of("*"));
    configuration.setExposedHeaders(List.of("Mcp-Session-Id", "Retry-After", SearchPaging.HAS_NEXT_HEADER));
    configuration.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    // The first matching path counts. Without any allowed origin every cross-origin request gets 403.
    for (String path : ADMIN_PATHS) {
      source.registerCorsConfiguration(path, new CorsConfiguration());
    }
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
