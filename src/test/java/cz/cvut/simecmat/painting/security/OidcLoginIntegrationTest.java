package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@SpringJUnitWebConfig(OidcLoginIntegrationTest.TestConfig.class)
class OidcLoginIntegrationTest {
    private static final String ISSUER = "https://google.com";
    private static final String SUBJECT = "123456789012345678901";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokenClient;
    @Autowired
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private UserService userService;
    @MockitoBean(name = "oidcIdentityLoader")
    private OidcUserService identityLoader;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void logoutWithValidCsrfInvalidatesSession() throws Exception {
        var session = logInLocalUser(new MockHttpSession(context.getServletContext()));
        SecurityContext originalContext = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(originalContext).isNotNull();
        var authentication = originalContext.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();

        var logout = mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().doesNotExist("Location")).andReturn();

        assertThat(session.isInvalid()).isTrue();
        assertThat(originalContext.getAuthentication()).isNull();
        var resultingSession = logout.getRequest().getSession(false);
        if (resultingSession != null) {
            assertThat(resultingSession.getAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        }
    }

    @Test
    void logoutWithoutCsrfPreservesAuthentication() throws Exception {
        var session = logInLocalUser(new MockHttpSession(context.getServletContext()));
        SecurityContext originalContext = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(originalContext).isNotNull();
        var authentication = originalContext.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();

        mvc.perform(post("/logout").session(session))
                .andExpect(status().isForbidden());

        assertThat(session.isInvalid()).isFalse();
        assertThat(session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isSameAs(originalContext);
        assertThat(originalContext.getAuthentication()).isSameAs(authentication);
        assertThat(authentication.isAuthenticated()).isTrue();
    }

    @Test
    void logoutWithInvalidCsrfPreservesAuthentication() throws Exception {
        var session = logInLocalUser(new MockHttpSession(context.getServletContext()));
        SecurityContext originalContext = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(originalContext).isNotNull();
        var authentication = originalContext.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();

        mvc.perform(post("/logout").session(session).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());

        assertThat(session.isInvalid()).isFalse();
        assertThat(session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isSameAs(originalContext);
        assertThat(originalContext.getAuthentication()).isSameAs(authentication);
        assertThat(authentication.isAuthenticated()).isTrue();
    }

    @Test
    void rejectedLoginDoesNotAuthenticateSession() throws Exception {
        var start = mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection()).andReturn();
        MockHttpSession session = (MockHttpSession) start.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String redirectUrl = start.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).isNotNull();
        String state = UriComponentsBuilder.fromUriString(redirectUrl)
                .build().getQueryParams().getFirst("state");
        assertThat(state).isNotNull();

        var callback = mvc.perform(get("/login/oauth2/code/google").session(session)
                        .param("error", "access_denied")
                        .param("state", UriUtils.decode(state, StandardCharsets.UTF_8)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error")).andReturn();

        var failedSession = callback.getRequest().getSession(false);
        assertThat(failedSession).isNotNull();
        assertThat(failedSession.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        verifyNoInteractions(userService);
    }

    @Test
    void successfulLoginChangesSessionIdentifier() throws Exception {
        MockHttpSession session = new MockHttpSession(context.getServletContext());
        String originalSessionId = session.getId();

        var authenticatedSession = logInLocalUser(session);

        assertThat(authenticatedSession.getId()).isNotEqualTo(originalSessionId);
        SecurityContext savedContext = (SecurityContext) authenticatedSession.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(savedContext).isNotNull();
        var authentication = savedContext.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority).contains("ROLE_USER");
    }

    @Test
    void successfulLoginStoresLocalUserAuthenticationInSession() throws Exception {
        var authenticatedSession = logInLocalUser(new MockHttpSession(context.getServletContext()));
        assertThat(authenticatedSession.getAttribute("SPRING_SECURITY_LAST_EXCEPTION")).isNull();
        SecurityContext savedContext = (SecurityContext) authenticatedSession.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(savedContext).isNotNull();
        var authentication = savedContext.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getPrincipal()).isInstanceOf(OidcUser.class);
        OidcUser principal = (OidcUser) authentication.getPrincipal();
        assertThat(principal).isNotNull();
        assertThat(principal.getSubject()).isEqualTo(SUBJECT);
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority).contains("ROLE_USER");
    }

    private MockHttpSession logInLocalUser(MockHttpSession existingSession) throws Exception {
        var start = mvc.perform(get("/oauth2/authorization/google").session(existingSession))
                .andExpect(status().is3xxRedirection()).andReturn();
        MockHttpSession session = (MockHttpSession) start.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String redirectUrl = start.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).isNotNull();
        var parameters = UriComponentsBuilder.fromUriString(redirectUrl)
                .build().getQueryParams();
        String nonce = parameters.getFirst("nonce");
        String state = parameters.getFirst("state");
        assertThat(nonce).isNotNull();
        assertThat(state).isNotNull();
        Instant now = Instant.now();
        Map<String, Object> claims = Map.of(
                "iss", ISSUER, "sub", SUBJECT, "aud", List.of("test-client"),
                "nonce", UriUtils.decode(nonce, StandardCharsets.UTF_8));
        Jwt jwt = new Jwt("test-id-token", now, now.plusSeconds(300), Map.of("alg", "RS256"), claims);
        when(jwtDecoder.decode("test-id-token")).thenReturn(jwt);
        when(tokenClient.getTokenResponse(any())).thenReturn(OAuth2AccessTokenResponse
                .withToken("test-access-token").tokenType(OAuth2AccessToken.TokenType.BEARER)
                .scopes(Set.of("openid")).additionalParameters(Map.of("id_token", "test-id-token"))
                .build());
        OidcIdToken idToken = new OidcIdToken("test-id-token", now, now.plusSeconds(300), claims);
        when(identityLoader.loadUser(any())).thenReturn(new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken));
        when(userService.findByOidcIssuerAndOidcSubject(ISSUER, SUBJECT))
                .thenReturn(Optional.of(new User("alice", ISSUER, SUBJECT)));

        var callback = mvc.perform(get("/login/oauth2/code/google").session(session)
                        .with(request -> {
                            request.setRequestedSessionId(session.getId());
                            request.setRequestedSessionIdValid(true);
                            request.setRequestedSessionIdFromCookie(true);
                            return request;
                        })
                        .param("code", "test-code").param("state",
                                UriUtils.decode(state, StandardCharsets.UTF_8)))
                .andExpect(status().is3xxRedirection()).andReturn();

        var authenticatedSession = callback.getRequest().getSession(false);
        assertThat(authenticatedSession).isNotNull();
        assertThat(authenticatedSession).isInstanceOf(MockHttpSession.class);
        return (MockHttpSession) authenticatedSession;
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import(SecurityConfig.class)
    static class TestConfig {
        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("google")
                    .clientId("test-client").clientSecret("test-secret")
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid").authorizationUri(ISSUER + "/authorize")
                    .tokenUri(ISSUER + "/token").jwkSetUri(ISSUER + "/jwks")
                    .issuerUri(ISSUER).userNameAttributeName("sub").clientName("Test Google").build());
        }

        @Bean
        OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokenClient() {
            return mock();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return mock(JwtDecoder.class);
        }

        @Bean
        JwtDecoderFactory<ClientRegistration> jwtDecoderFactory(JwtDecoder decoder) {
            return _ -> decoder;
        }
    }
}
