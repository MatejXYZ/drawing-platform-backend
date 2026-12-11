package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.UserService;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    @Mock
    private UserService userService;

    @Mock
    private OidcUserService oidcIdentityLoader;

    @Mock
    private OidcUserRequest userRequest;

    @Test
    void propagatesLocalUserLookupFailure() {
        String issuer = "https://google.com";
        String subject = "123456789012345678901";
        Instant issuedAt = Instant.parse("2026-12-11T10:00:00Z");
        OidcIdToken idToken = new OidcIdToken(
                "test-id-token", issuedAt, issuedAt.plusSeconds(300),
                Map.of("iss", issuer, "sub", subject));
        OidcUser externalUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        IllegalStateException lookupFailure = new IllegalStateException("Local-user lookup failed");
        when(oidcIdentityLoader.loadUser(userRequest)).thenReturn(externalUser);
        when(userService.findByOidcIssuerAndOidcSubject(issuer, subject))
                .thenThrow(lookupFailure);

        var service = new SecurityConfig().oidcUserService(userService, oidcIdentityLoader);

        assertThatThrownBy(() -> service.loadUser(userRequest)).isSameAs(lookupFailure);
        verify(userService).findByOidcIssuerAndOidcSubject(issuer, subject);
    }

    @Test
    void preservesOidcPrincipalWhenAddingLocalRole() {
        String issuer = "https://google.com";
        String subject = "123456789012345678901";
        Instant issuedAt = Instant.parse("2026-12-11T10:00:00Z");
        OidcIdToken idToken = new OidcIdToken(
                "test-id-token", issuedAt, issuedAt.plusSeconds(300),
                Map.of("iss", issuer, "sub", subject));
        OidcUserInfo userInfo = new OidcUserInfo(
                Map.of("sub", subject, "name", "Alice", "email", "alice@example.com"));
        OidcUser externalUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER"),
                        new SimpleGrantedAuthority("SCOPE_openid")), idToken, userInfo);
        when(oidcIdentityLoader.loadUser(userRequest)).thenReturn(externalUser);
        when(userService.findByOidcIssuerAndOidcSubject(issuer, subject))
                .thenReturn(Optional.of(new User("alice", issuer, subject)));

        OidcUser principal = new SecurityConfig()
                .oidcUserService(userService, oidcIdentityLoader)
                .loadUser(userRequest);

        assertThat(principal).isNotNull();
        assertThat(principal.getIdToken()).isSameAs(idToken);
        assertThat(principal.getUserInfo()).isSameAs(userInfo);
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsAll(externalUser.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority).toList());
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_USER");
    }

    @Test
    void existingLocalAdminReceivesAdminRole() {
        String issuer = "https://google.com";
        String subject = "123456789012345678901";
        Instant issuedAt = Instant.parse("2026-12-11T10:00:00Z");
        OidcIdToken idToken = new OidcIdToken(
                "test-id-token", issuedAt, issuedAt.plusSeconds(300),
                Map.of("iss", issuer, "sub", subject));
        OidcUser externalUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        User localUser = new User("alice", issuer, subject);
        localUser.setRole(Role.ADMIN);
        when(oidcIdentityLoader.loadUser(userRequest)).thenReturn(externalUser);
        when(userService.findByOidcIssuerAndOidcSubject(issuer, subject))
                .thenReturn(Optional.of(localUser));

        OidcUser principal = new SecurityConfig()
                .oidcUserService(userService, oidcIdentityLoader)
                .loadUser(userRequest);

        assertThat(principal).isNotNull();
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_ADMIN")
                .doesNotContain("ROLE_USER");
    }

    @Test
    void existingLocalUserReceivesUserRole() {
        String issuer = "https://google.com";
        String subject = "123456789012345678901";
        Instant issuedAt = Instant.parse("2026-12-11T10:00:00Z");
        OidcIdToken idToken = new OidcIdToken(
                "test-id-token", issuedAt, issuedAt.plusSeconds(300),
                Map.of("iss", issuer, "sub", subject));
        OidcUser externalUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        User localUser = new User("alice", issuer, subject);
        when(oidcIdentityLoader.loadUser(userRequest)).thenReturn(externalUser);
        when(userService.findByOidcIssuerAndOidcSubject(issuer, subject))
                .thenReturn(Optional.of(localUser));

        OidcUser principal = new SecurityConfig()
                .oidcUserService(userService, oidcIdentityLoader)
                .loadUser(userRequest);

        assertThat(principal).isNotNull();
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_USER")
                .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void unknownOidcIdentityReceivesNoApplicationRoleAndIsNotRegistered() {
        String issuer = "https://google.com";
        String subject = "123456789012345678901";
        Instant issuedAt = Instant.parse("2026-12-11T10:00:00Z");
        OidcIdToken idToken = new OidcIdToken(
                "test-id-token", issuedAt, issuedAt.plusSeconds(300),
                Map.of("iss", issuer, "sub", subject));
        OidcUser externalUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        when(oidcIdentityLoader.loadUser(userRequest)).thenReturn(externalUser);
        when(userService.findByOidcIssuerAndOidcSubject(issuer, subject))
                .thenReturn(Optional.empty());

        OidcUser principal = new SecurityConfig()
                .oidcUserService(userService, oidcIdentityLoader)
                .loadUser(userRequest);

        assert principal != null;
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .doesNotContain("ROLE_USER", "ROLE_ADMIN");
        verify(userService).findByOidcIssuerAndOidcSubject(issuer, subject);
        verifyNoMoreInteractions(userService);
    }
}
