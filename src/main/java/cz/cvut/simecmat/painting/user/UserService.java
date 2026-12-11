package cz.cvut.simecmat.painting.user;

import cz.cvut.simecmat.painting.user.exceptions.InvalidUsernameException;
import cz.cvut.simecmat.painting.user.exceptions.UserAlreadyRegisteredException;
import cz.cvut.simecmat.painting.user.exceptions.UserNotFoundException;
import cz.cvut.simecmat.painting.user.exceptions.UsernameAlreadyExistsException;
import jakarta.transaction.Transactional;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<User> findByOidcIssuerAndOidcSubject(String oidcIssuer, String oidcSubject) {
        return userRepository.findByOidcIssuerAndOidcSubject(
                oidcIssuer, oidcSubject
        );
    }

    @Transactional
    public User registerOidcUser(String issuer, String subject, String username) {
        if (issuer == null || issuer.isBlank()
                || subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Invalid OIDC identity");
        }

        if (username == null || username.isBlank() || username.length() > 100) {
            throw new InvalidUsernameException();
        }

        if (userRepository.existsByUsername(username)) {
            throw new UsernameAlreadyExistsException(username);
        }

        if (userRepository.existsByOidcIssuerAndOidcSubject(issuer, subject)) {
            throw new UserAlreadyRegisteredException();
        }

        User user = new User(
                username,
                issuer,
                subject
        );

        user.setRole(Role.USER);

        return userRepository.save(user);
    }

    public User getCurrentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            throw new InsufficientAuthenticationException("Authenticated OIDC user is required");
        }

        return findByOidcIssuerAndOidcSubject(
                Objects.requireNonNull(oidcUser.getIssuer()).toString(),
                oidcUser.getSubject()
        ).orElseThrow(UserNotFoundException::new);
    }
}
