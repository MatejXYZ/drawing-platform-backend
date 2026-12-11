package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
    void unknownOidcIdentityReceivesNoApplicationRoleAndIsNotRegistered() {
        String issuer = "https://accounts.google.com";
        String subject = "google-subject-123";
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
