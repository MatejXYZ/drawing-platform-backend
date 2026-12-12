package cz.cvut.simecmat.painting.security;

import cz.cvut.simecmat.painting.user.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

/**
 * Reject sessions whose previously registered account no longer exists.
 */
@NullMarked
public class DeletedAccountSessionFilter extends OncePerRequestFilter {
    private final UserService userService;
    private final JacksonJsonHttpMessageConverter jsonConverter = new JacksonJsonHttpMessageConverter();
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    public DeletedAccountSessionFilter(UserService userService,
                                SecurityContextRepository securityContextRepository) {
        this.userService = userService;
        logoutHandler.setSecurityContextRepository(securityContextRepository);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // Only check requests that claim their sender is registered
        if (authentication != null && hasApplicationRole(authentication)) {

            if (!(authentication.getPrincipal() instanceof OidcUser principal)) {
                throw new InsufficientAuthenticationException("Authenticated OIDC user is required");
            }

            String issuer = Objects.requireNonNull(principal.getIssuer()).toString();

            boolean accountExists = userService.findByOidcIssuerAndOidcSubject(
                    issuer, principal.getSubject()
            ).isPresent();

            if (!accountExists) {
                logoutHandler.logout(request, response, authentication);
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNAUTHORIZED, "The local user account no longer exists"
                );
                jsonConverter.write(problem, MediaType.APPLICATION_PROBLEM_JSON,
                        new ServletServerHttpResponse(response));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean hasApplicationRole(Authentication authentication) {
        return authentication.isAuthenticated()
                && authentication.getAuthorities().stream().anyMatch(authority ->
                        "ROLE_USER".equals(authority.getAuthority())
                                || "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
