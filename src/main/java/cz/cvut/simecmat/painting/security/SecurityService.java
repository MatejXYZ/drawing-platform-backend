package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
public class SecurityService {
    private final SecurityContextRepository securityContextRepository;

    public SecurityService(SecurityContextRepository securityContextRepository) {
        this.securityContextRepository = securityContextRepository;
    }

    public void updateAndSaveAuthentication(
            User user,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (!(SecurityContextHolder.getContext().getAuthentication()
                instanceof OAuth2AuthenticationToken authentication)
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OidcUser principal)) {
            throw new InsufficientAuthenticationException("Authenticated OIDC user is required");
        }

        Set<GrantedAuthority> authorities = authoritiesWithUserRole(authentication, user);

        OidcUser updatedPrincipal = new DefaultOidcUser(
                authorities, principal.getIdToken(), principal.getUserInfo()
        );
        OAuth2AuthenticationToken updatedAuthentication = new OAuth2AuthenticationToken(
                updatedPrincipal, authorities, authentication.getAuthorizedClientRegistrationId()
        );
        updatedAuthentication.setDetails(authentication.getDetails());

        SecurityContext context = replaceSecurityContext(updatedAuthentication);
        securityContextRepository.saveContext(context, request, response);
    }

    private SecurityContext replaceSecurityContext(OAuth2AuthenticationToken authentication) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        return context;
    }

    private Set<GrantedAuthority> authoritiesWithUserRole(
            OAuth2AuthenticationToken authentication, User user
    ) {
        Set<GrantedAuthority> authorities = new HashSet<>(authentication.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        return authorities;
    }
}
