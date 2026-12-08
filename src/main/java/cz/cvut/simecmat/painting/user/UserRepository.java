package cz.cvut.simecmat.painting.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByOidcIssuerAndOidcSubject(String oidcIssuer, String oidcSubject);

    boolean existsByUsername(String username);
    boolean existsByOidcIssuerAndOidcSubject(String oidcIssuer, String oidcSubject);
}
