package cz.cvut.simecmat.painting.user;

import cz.cvut.simecmat.painting.user.exceptions.UserAlreadyRegisteredException;
import cz.cvut.simecmat.painting.user.exceptions.UsernameAlreadyExistsException;
import org.springframework.stereotype.Service;

import java.util.Optional;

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

    public User registerOidcUser(String issuer, String subject, String username) {
        if (issuer == null || issuer.isBlank()
                || subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Invalid OIDC identity");
        }

        if (username == null || username.isBlank() || username.length() > 100) {
            throw new IllegalArgumentException("Username must be non-blank and at most 100 characters");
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

        return userRepository.save(user);
    }
}
