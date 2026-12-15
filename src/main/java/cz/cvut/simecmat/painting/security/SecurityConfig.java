package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.UserService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService,
            SecurityContextRepository securityContextRepository,
            UserService userService,
            SecurityErrorHandler securityErrorHandler
    ) {
        var authenticationEntryPoint = DelegatingAuthenticationEntryPoint.builder()
                .addEntryPointFor(
                    securityErrorHandler,
                    PathPatternRequestMatcher.withDefaults().matcher("/api/**")
                )
                .defaultEntryPoint(
                    new LoginUrlAuthenticationEntryPoint("/login")
                )
                .build();

        return http
                .authorizeHttpRequests((authorize) -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/paintings","/api/paintings/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/paintings").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/paintings/*/strokes").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/paintings/*/thumbnail").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/paintings/*/publish").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/paintings/*/forks").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/users/me").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/users/me/paintings").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/users").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/users").hasRole("ADMIN")
                        .anyRequest().denyAll()
                )
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository)
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(securityErrorHandler)
                )
                .addFilterBefore(
                        new DeletedAccountSessionFilter(userService, securityContextRepository,
                                securityErrorHandler),
                        AuthorizationFilter.class
                )
                .oauth2Login(oauth -> oauth
                        .userInfoEndpoint(userInfo ->
                                userInfo.oidcUserService(oidcUserService)
                        )
                )
                .logout(logout -> logout.logoutSuccessHandler(
                        new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)
                ))
                .csrf(CsrfConfigurer::spa)
                .build();
    }

    @Bean
    SecurityErrorHandler securityErrorHandler() {
        return new SecurityErrorHandler();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(
                new RequestAttributeSecurityContextRepository(),
                new HttpSessionSecurityContextRepository()
        );
    }

    @Bean
    OidcUserService oidcIdentityLoader() {
        return new OidcUserService();
    }

    @Bean
    OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService(
            UserService userService, OidcUserService oidcIdentityLoader) {

        return userRequest -> {
            OidcUser oidcUser = oidcIdentityLoader.loadUser(userRequest);

            String issuer = Objects.requireNonNull(oidcUser.getIssuer()).toString();
            String subject = oidcUser.getSubject();

            Set<GrantedAuthority> authorities =
                    new HashSet<>(oidcUser.getAuthorities());

            userService.findByOidcIssuerAndOidcSubject(issuer, subject)
                    .ifPresent(user ->
                            authorities.add(
                                    new SimpleGrantedAuthority(
                                            "ROLE_" + user.getRole().name()
                                    )
                            )
                    );

            return new DefaultOidcUser(
                    authorities,
                    oidcUser.getIdToken(),
                    oidcUser.getUserInfo()
            );
        };
    }
}
