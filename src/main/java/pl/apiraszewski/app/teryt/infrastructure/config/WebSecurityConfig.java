package pl.apiraszewski.app.teryt.infrastructure.config;

import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
//import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
//import org.springframework.security.config.annotation.web.builders.HttpSecurity;
//import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
////import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
//import org.springframework.security.config.http.SessionCreationPolicy;
//import org.springframework.security.web.SecurityFilterChain;

//import static org.springframework.security.config.Customizer.withDefaults;


@Configuration
//@EnableWebSecurity
//@EnableGlobalMethodSecurity(prePostEnabled = true)
@AllArgsConstructor
public class WebSecurityConfig  {


//    @Override
//    protected void configure(HttpSecurity httpSecurity) throws Exception {
//        httpSecurity.headers().frameOptions().sameOrigin().and().headers().cacheControl().disable().and().authorizeRequests().antMatchers("/api/v1/terc/csv/**").hasIpAddress("127.0.0.1").antMatchers("/api/v1/simc/csv/**").hasIpAddress("127.0.0.1").antMatchers("/api/v1/ulic/csv/**").hasIpAddress("127.0.0.1").anyRequest().permitAll().and().cors().disable().csrf().disable();
//        httpSecurity.sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS);
//
//
//    }
//
//    @Bean
//    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
//        http
//                .authorizeHttpRequests((authz) -> authz.and()
//                        .antMatchers("/api/v1/terc/csv/**").hasIpAddress("127.0.0.1").antMatchers("/api/v1/simc/csv/**").hasIpAddress("127.0.0.1").antMatchers("/api/v1/ulic/csv/**").hasIpAddress("127.0.0.1").anyRequest().permitAll()
//                )
//                .httpBasic(withDefaults());
//        return http.build();
//    }


}
