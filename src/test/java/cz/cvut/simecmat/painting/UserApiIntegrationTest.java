package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.user.Role;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret"
})
@Import({TestcontainersConfiguration.class, UserApiIntegrationTest.OidcTestConfiguration.class})
class UserApiIntegrationTest {
    private static final String ISSUER = "https://google.com";
    private static final String SUBJECT = "123456789012345678901";
    private static final String TARGET_SUBJECT = "123456789012345678902";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokenClient;
    @Autowired
    private JwtDecoder jwtDecoder;
    @MockitoBean(name = "oidcIdentityLoader")
    private OidcUserService identityLoader;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        reset(tokenClient, jwtDecoder);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void currentUserPersistsAcrossRequests(Role role) throws Exception {
        saveUser("alice", SUBJECT, role);
        MockHttpSession session = logIn();

        mvc.perform(get("/api/users/me").session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @ParameterizedTest(name = "{0} {1}, Accept {2}")
    @MethodSource("anonymousRequests")
    void rejectsAnonymousRequests(HttpMethod method, String path, MediaType accept) throws Exception {
        assertDeniedRequest(method, path, accept, null, 401);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("pendingUserRequests")
    void rejectsPendingUserRequests(HttpMethod method, String path) throws Exception {
        MockHttpSession session = oidcSession("OIDC_USER");

        assertDeniedRequest(method, path, MediaType.APPLICATION_JSON, session, 403);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("regularUserAdminRequests")
    void rejectsRegularUserAdminRequests(HttpMethod method, String path) throws Exception {
        saveUser("alice", SUBJECT, Role.USER);
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_USER");

        assertDeniedRequest(method, path, MediaType.APPLICATION_JSON, session, 403);
    }

    @Test
    void registrationUpgradesSessionUsingTrustedIdentity() throws Exception {
        MockHttpSession session = logIn();
        SecurityContext originalContext = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(originalContext).isNotNull();
        var originalAuthentication = (OAuth2AuthenticationToken) originalContext.getAuthentication();
        assertThat(originalAuthentication).isNotNull();
        var originalPrincipal = (OidcUser) originalAuthentication.getPrincipal();
        List<String> authoritiesBefore = sessionAuthorities(session);
        assertThat(authoritiesBefore).doesNotContain("ROLE_USER", "ROLE_ADMIN");
        assertThat(originalPrincipal.getUserInfo()).isNotNull();

        var registration = mvc.perform(post("/api/users").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"alice","issuer":"https://untrusted.example",
                                 "subject":"999999999999999999999","role":"ADMIN"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/users/me"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.*", hasSize(2)))
                .andReturn();

        var users = userRepository.findAll();
        assertThat(users).hasSize(1);
        User saved = users.getFirst();
        assertThat(saved.getUsername()).isEqualTo("alice");
        assertThat(saved.getOidcIssuer()).isEqualTo(ISSUER);
        assertThat(saved.getOidcSubject()).isEqualTo(SUBJECT);
        assertThat(saved.getRole()).isEqualTo(Role.USER);

        MockHttpSession upgradedSession = (MockHttpSession) registration.getRequest().getSession(false);
        assertThat(upgradedSession).isNotNull();
        SecurityContext updatedContext = (SecurityContext) upgradedSession.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(updatedContext).isNotNull();
        var updatedAuthentication = (OAuth2AuthenticationToken) updatedContext.getAuthentication();
        assertThat(updatedAuthentication).isNotNull();
        var updatedPrincipal = (OidcUser) updatedAuthentication.getPrincipal();
        assertThat(updatedAuthentication.isAuthenticated()).isTrue();
        assertThat(updatedAuthentication.getAuthorizedClientRegistrationId())
                .isEqualTo(originalAuthentication.getAuthorizedClientRegistrationId());
        assertThat(updatedPrincipal.getIdToken()).isEqualTo(originalPrincipal.getIdToken());
        assertThat(updatedPrincipal.getUserInfo()).isEqualTo(originalPrincipal.getUserInfo());
        assertThat(sessionAuthorities(upgradedSession))
                .containsAll(authoritiesBefore).contains("ROLE_USER").doesNotContain("ROLE_ADMIN");

        mvc.perform(get("/api/users/me").session(upgradedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registrationFailures")
    void rejectsRegistrationFailures(String name, String body, int expectedStatus) throws Exception {
        saveUser("reserved", TARGET_SUBJECT, Role.USER);
        MockHttpSession session = logIn();
        List<UserSnapshot> usersBefore = userSnapshots();
        List<String> authoritiesBefore = sessionAuthorities(session);
        var registration = post("/api/users").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            registration.content(body);
        }

        var result = mvc.perform(registration)
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value(expectedStatus == 400 ? "Bad Request" : "Conflict"))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
        assertThat(session.isInvalid()).isFalse();
        assertThat(sessionAuthorities((MockHttpSession) result.getRequest().getSession(false)))
                .isEqualTo(authoritiesBefore);
    }

    private static Stream<Arguments> registrationFailures() {
        return Stream.of(
                arguments("blank username", "{\"username\":\"   \"}", 400),
                arguments("malformed JSON", "{", 400),
                arguments("missing body", null, 400),
                arguments("reserved username", "{\"username\":\"reserved\"}", 409)
        );
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void rejectsRepeatRegistration(Role role) throws Exception {
        saveUser("alice", SUBJECT, role);
        MockHttpSession session = logIn();
        List<UserSnapshot> usersBefore = userSnapshots();
        List<String> authoritiesBefore = sessionAuthorities(session);

        var result = mvc.perform(post("/api/users").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new-user\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
        assertThat(session.isInvalid()).isFalse();
        assertThat(sessionAuthorities((MockHttpSession) result.getRequest().getSession(false)))
                .isEqualTo(authoritiesBefore);
    }

    @ParameterizedTest(name = "CSRF token: {0}")
    @ValueSource(strings = {"missing", "invalid"})
    void rejectsRegistrationWithoutValidCsrf(String token) throws Exception {
        MockHttpSession session = oidcSession("OIDC_USER");
        List<UserSnapshot> usersBefore = userSnapshots();
        List<String> authoritiesBefore = sessionAuthorities(session);
        var registration = post("/api/users").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"alice\"}");
        if (token.equals("invalid")) {
            registration.with(csrf().useInvalidToken());
        }

        var result = mvc.perform(registration)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
        assertThat(session.isInvalid()).isFalse();
        assertThat(sessionAuthorities((MockHttpSession) result.getRequest().getSession(false)))
                .isEqualTo(authoritiesBefore);
    }

    @ParameterizedTest(name = "CSRF token: {0}")
    @ValueSource(strings = {"missing", "invalid"})
    void rejectsDeletionWithoutValidCsrf(String token) throws Exception {
        saveUser("admin", SUBJECT, Role.ADMIN);
        User target = saveUser("target", TARGET_SUBJECT, Role.USER);
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_ADMIN");
        List<UserSnapshot> usersBefore = userSnapshots();
        List<String> authoritiesBefore = sessionAuthorities(session);
        var deletion = delete("/api/users/{id}", target.getId()).session(session);
        if (token.equals("invalid")) {
            deletion.with(csrf().useInvalidToken());
        }

        var result = mvc.perform(deletion)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
        assertThat(session.isInvalid()).isFalse();
        assertThat(sessionAuthorities((MockHttpSession) result.getRequest().getSession(false)))
                .isEqualTo(authoritiesBefore);
    }

    @Test
    void listsUsers() throws Exception {
        User alice = saveUser("alice", "123456789012345678903", Role.USER);
        User bob = saveUser("bob", TARGET_SUBJECT, Role.USER);
        User admin = saveUser("admin", SUBJECT, Role.ADMIN);
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_ADMIN");

        var firstPage = mvc.perform(get("/api/users?page=0&size=2").session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(4)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(2)));

        List<User> expected = List.of(admin, alice);
        for (int i = 0; i < expected.size(); i++) {
            User user = expected.get(i);
            String entry = "$.content[" + i + "]";
            firstPage.andExpect(jsonPath(entry + ".*", hasSize(4)))
                    .andExpect(jsonPath(entry + ".id").value(user.getId().toString()))
                    .andExpect(jsonPath(entry + ".username").value(user.getUsername()))
                    .andExpect(jsonPath(entry + ".role").value(user.getRole().name()))
                    .andExpect(jsonPath(entry + ".registeredAt").value(user.getRegisteredAt().toString()));
        }

        mvc.perform(get("/api/users?page=1&size=2").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value(bob.getUsername()));
    }

    @Test
    void deletesRegularUser() throws Exception {
        saveUser("admin", SUBJECT, Role.ADMIN);
        List<UserSnapshot> adminBefore = userSnapshots();
        User target = saveUser("target", TARGET_SUBJECT, Role.USER);
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_ADMIN");

        mvc.perform(delete("/api/users/{id}", target.getId()).session(session).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().doesNotExist("Location"));

        assertThat(userRepository.existsById(target.getId())).isFalse();
        assertThat(userSnapshots()).containsExactlyElementsOf(adminBefore);
    }

    @ParameterizedTest
    @CsvSource({
            "00000000-0000-0000-0000-000000000001, 404, Not Found",
            "not-a-uuid, 400, Bad Request"
    })
    void rejectsMissingOrMalformedDeletionTarget(String id, int expectedStatus, String title) throws Exception {
        saveUser("admin", SUBJECT, Role.ADMIN);
        List<UserSnapshot> usersBefore = userSnapshots();
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_ADMIN");

        mvc.perform(delete("/api/users/{id}", id).session(session).with(csrf()))
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"));

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
    }

    @ParameterizedTest(name = "self deletion: {0}")
    @ValueSource(booleans = {false, true})
    void rejectsAdminDeletion(boolean self) throws Exception {
        User admin = saveUser("admin", SUBJECT, Role.ADMIN);
        User otherAdmin = saveUser("other-admin", TARGET_SUBJECT, Role.ADMIN);
        List<UserSnapshot> usersBefore = userSnapshots();
        MockHttpSession session = oidcSession("OIDC_USER", "ROLE_ADMIN");
        UUID targetId = self ? admin.getId() : otherAdmin.getId();

        mvc.perform(delete("/api/users/{id}", targetId).session(session).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"));

        assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
    }

    @Test
    void rejectsDeletedAccountSession() throws Exception {
        saveUser("admin", SUBJECT, Role.ADMIN);
        User target = saveUser("target", TARGET_SUBJECT, Role.USER);
        MockHttpSession adminSession = oidcSession("OIDC_USER", "ROLE_ADMIN");
        MockHttpSession targetSession = oidcSessionFor(TARGET_SUBJECT, "OIDC_USER", "ROLE_USER");

        mvc.perform(get("/api/users/me").session(targetSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("target"));

        mvc.perform(delete("/api/users/{id}", target.getId()).session(adminSession).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/users/me").session(targetSession))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"));

        assertThat(targetSession.isInvalid()).isTrue();
    }

    private void assertDeniedRequest(HttpMethod method, String path, MediaType accept,
                                     MockHttpSession session, int expectedStatus) throws Exception {
        if (method.equals(HttpMethod.DELETE)) {
            User target = saveUser("target", TARGET_SUBJECT, Role.USER);
            path = path.replace("{id}", target.getId().toString());
        }
        List<UserSnapshot> usersBefore = userSnapshots();
        List<String> authoritiesBefore = sessionAuthorities(session);

        MockHttpServletRequestBuilder apiRequest = request(method, path).accept(accept);
        if (session != null) {
            apiRequest.session(session);
        }
        if (method.equals(HttpMethod.POST)) {
            apiRequest.contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"new-user\"}");
        }
        boolean writeRequest = method.equals(HttpMethod.POST) || method.equals(HttpMethod.DELETE);
        if (writeRequest) {
            apiRequest.with(csrf());
        }

        var result = mvc.perform(apiRequest)
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value(expectedStatus == 401 ? "Unauthorized" : "Forbidden"))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        if (writeRequest) {
            assertThat(userSnapshots()).containsExactlyInAnyOrderElementsOf(usersBefore);
            MockHttpSession resultingSession = (MockHttpSession) result.getRequest().getSession(false);
            assertThat(sessionAuthorities(resultingSession)).isEqualTo(authoritiesBefore);
        }
    }

    private static Stream<Arguments> anonymousRequests() {
        return Stream.of(
                arguments(HttpMethod.GET, "/api/users/me", MediaType.APPLICATION_JSON),
                arguments(HttpMethod.GET, "/api/users", MediaType.APPLICATION_JSON),
                arguments(HttpMethod.POST, "/api/users", MediaType.APPLICATION_JSON),
                arguments(HttpMethod.DELETE, "/api/users/{id}", MediaType.APPLICATION_JSON),
                arguments(HttpMethod.GET, "/api/users/me", MediaType.TEXT_HTML),
                arguments(HttpMethod.GET, "/api/users", MediaType.TEXT_HTML),
                arguments(HttpMethod.POST, "/api/users", MediaType.TEXT_HTML),
                arguments(HttpMethod.DELETE, "/api/users/{id}", MediaType.TEXT_HTML)
        );
    }

    private static Stream<Arguments> pendingUserRequests() {
        return Stream.of(
                arguments(HttpMethod.GET, "/api/users/me"),
                arguments(HttpMethod.GET, "/api/users"),
                arguments(HttpMethod.DELETE, "/api/users/{id}")
        );
    }

    private static Stream<Arguments> regularUserAdminRequests() {
        return Stream.of(
                arguments(HttpMethod.GET, "/api/users"),
                arguments(HttpMethod.DELETE, "/api/users/{id}")
        );
    }

    private MockHttpSession oidcSession(String... authorityNames) {
        return oidcSessionFor(SUBJECT, authorityNames);
    }

    private MockHttpSession oidcSessionFor(String subject, String... authorityNames) {
        Instant now = Instant.now();
        OidcIdToken idToken = new OidcIdToken("test-id-token", now, now.plusSeconds(300),
                Map.of("iss", ISSUER, "sub", subject));
        var authorities = Arrays.stream(authorityNames).map(SimpleGrantedAuthority::new).toList();
        var principal = new DefaultOidcUser(authorities, idToken);
        var authentication = new OAuth2AuthenticationToken(principal, authorities, "google");
        SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
        securityContext.setAuthentication(authentication);
        MockHttpSession session = new MockHttpSession(context.getServletContext());
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext);
        return session;
    }

    private User saveUser(String username, String subject, Role role) {
        User user = new User(username, ISSUER, subject);
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private MockHttpSession logIn() throws Exception {
        var start = mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection()).andReturn();
        MockHttpSession session = (MockHttpSession) start.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String redirectUrl = start.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).isNotNull();
        var parameters = UriComponentsBuilder.fromUriString(redirectUrl).build().getQueryParams();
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
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken,
                new OidcUserInfo(Map.of("sub", SUBJECT, "name", "Alice"))));

        var callback = mvc.perform(get("/login/oauth2/code/google").session(session)
                        .with(req -> {
                            req.setRequestedSessionId(session.getId());
                            req.setRequestedSessionIdValid(true);
                            req.setRequestedSessionIdFromCookie(true);
                            return req;
                        })
                        .param("code", "test-code")
                        .param("state", UriUtils.decode(state, StandardCharsets.UTF_8)))
                .andExpect(status().is3xxRedirection()).andReturn();

        MockHttpSession authenticatedSession = (MockHttpSession) callback.getRequest().getSession(false);
        assertThat(authenticatedSession).isNotNull();
        return authenticatedSession;
    }

    private List<UserSnapshot> userSnapshots() {
        return userRepository.findAll().stream().map(user -> new UserSnapshot(
                user.getId(), user.getUsername(), user.getRole(), user.getOidcIssuer(),
                user.getOidcSubject(), user.getRegisteredAt()
        )).toList();
    }

    private List<String> sessionAuthorities(MockHttpSession session) {
        if (session == null) {
            return List.of();
        }
        SecurityContext securityContext = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        Authentication authentication = securityContext == null ? null : securityContext.getAuthentication();
        if (authentication == null) {
            return List.of();
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(Objects::nonNull)
                .sorted()
                .toList();
    }

    private record UserSnapshot(UUID id, String username, Role role, String issuer,
                                String subject, Instant registeredAt) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class OidcTestConfiguration {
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
            return mock();
        }

        @Bean
        JwtDecoderFactory<ClientRegistration> jwtDecoderFactory(JwtDecoder decoder) {
            return _ -> decoder;
        }
    }
}
