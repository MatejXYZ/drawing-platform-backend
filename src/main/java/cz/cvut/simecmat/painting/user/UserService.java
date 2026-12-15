package cz.cvut.simecmat.painting.user;

import cz.cvut.simecmat.painting.error.ResourceNotFoundException;
import cz.cvut.simecmat.painting.painting.PaintingService;
import cz.cvut.simecmat.painting.user.exceptions.InvalidUsernameException;
import cz.cvut.simecmat.painting.user.exceptions.UserAlreadyRegisteredException;
import cz.cvut.simecmat.painting.user.exceptions.UserNotFoundException;
import cz.cvut.simecmat.painting.user.exceptions.UsernameAlreadyExistsException;
import jakarta.transaction.Transactional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PaintingService paintingService;

    public UserService(UserRepository userRepository, PaintingService paintingService) {
        this.userRepository = userRepository;
        this.paintingService = paintingService;
    }

    public Optional<User> findByOidcIssuerAndOidcSubject(String oidcIssuer, String oidcSubject) {
        return userRepository.findByOidcIssuerAndOidcSubject(
                oidcIssuer, oidcSubject
        );
    }

    public Page<User> getUsers(Pageable pageable) {
        return userRepository.findAll(pageable);
    }

    @Transactional
    public void deleteUser(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getRole() == Role.ADMIN) {
            throw new AccessDeniedException("Administrator accounts cannot be deleted");
        }

        paintingService.deletePaintingsOwnedBy(id);
        userRepository.delete(user);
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

        try {
            User savedUser = userRepository.save(user);
            // Flush immediate unique constraints before the transaction commits outside this method.
            userRepository.flush();
            return savedUser;
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception;
            while (cause != null) {
                if (cause instanceof ConstraintViolationException violation) {
                    if ("uq_user_username".equals(violation.getConstraintName())) {
                        throw new UsernameAlreadyExistsException(username);
                    }
                    if ("uq_user_oidc_identity".equals(violation.getConstraintName())) {
                        throw new UserAlreadyRegisteredException();
                    }
                }
                cause = cause.getCause();
            }
            throw exception;
        }
    }

    public User getCurrentUser() {
        return findCurrentUser().orElseThrow(() ->
                new InsufficientAuthenticationException("Registered application user is required"));
    }

    public Optional<User> findCurrentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(authority ->
                        "ROLE_USER".equals(authority.getAuthority())
                                || "ROLE_ADMIN".equals(authority.getAuthority()))) {
            return Optional.empty();
        }

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            throw new InsufficientAuthenticationException("Authenticated OIDC user is required");
        }

        User user = findByOidcIssuerAndOidcSubject(
                Objects.requireNonNull(oidcUser.getIssuer()).toString(),
                oidcUser.getSubject()
        ).orElseThrow(UserNotFoundException::new);

        return Optional.of(user);
    }

    public UUID getCurrentUserId() {
        return findCurrentUser().map(User::getId).orElse(null);
    }
}
