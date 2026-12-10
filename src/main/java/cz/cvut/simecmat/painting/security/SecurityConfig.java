package cz.cvut.simecmat.painting.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http
                .authorizeHttpRequests((authorize) -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/paintings","/api/paintings/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/users/me").authenticated()
                )
                .oauth2Login(Customizer.withDefaults())
                .build();
    }
}
