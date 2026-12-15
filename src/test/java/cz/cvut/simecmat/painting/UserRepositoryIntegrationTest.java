package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.like.LikeId;
import cz.cvut.simecmat.painting.painting.like.LikeRepository;
import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
import cz.cvut.simecmat.painting.user.Role;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class UserRepositoryIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaintingRepository paintingRepository;

    @Autowired
    private LikeRepository likeRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndLoadsUser() {
        User user = new User("alice", "https://google.com", "123456789012345678901");
        user.setRole(Role.ADMIN);

        User savedUser = userRepository.saveAndFlush(user);
        UUID id = savedUser.getId();
        assertThat(id).isNotNull();
        entityManager.clear();

        User loadedUser = userRepository.findById(id).orElseThrow();

        assertThat(loadedUser.getId()).isEqualTo(id);
        assertThat(loadedUser.getUsername()).isEqualTo("alice");
        assertThat(loadedUser.getOidcIssuer()).isEqualTo("https://google.com");
        assertThat(loadedUser.getOidcSubject()).isEqualTo("123456789012345678901");
        assertThat(loadedUser.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void savesAndLoadsRegistrationTimestamp() {
        User user = new User("alice", "https://google.com", "123456789012345678901");
        assertThat(user.getRegisteredAt()).isNull();

        User savedUser = userRepository.saveAndFlush(user);
        UUID id = savedUser.getId();
        Instant registeredAt = savedUser.getRegisteredAt();
        assertThat(registeredAt).isNotNull();
        entityManager.clear();

        User loadedUser = userRepository.findById(id).orElseThrow();

        assertThat(loadedUser.getRegisteredAt()).isEqualTo(registeredAt);
    }

    @Test
    void findsUserByOidcIdentity() {
        User alice = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        userRepository.save(new User(
                "bob", "https://google.com", "123456789012345678902"));
        userRepository.save(new User(
                "carol", "https://issuer.example", "123456789012345678901"));
        userRepository.flush();
        UUID aliceId = alice.getId();
        entityManager.clear();

        User foundUser = userRepository.findByOidcIssuerAndOidcSubject(
                "https://google.com", "123456789012345678901").orElseThrow();

        assertThat(foundUser.getId()).isEqualTo(aliceId);
    }

    @Test
    void rejectsDuplicateUsername() {
        userRepository.saveAndFlush(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User duplicateUsernameUser = new User(
                "alice", "https://google.com", "123456789012345678902");

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicateUsernameUser))
                .isInstanceOf(DataIntegrityViolationException.class)
                .cause()
                .isInstanceOfSatisfying(ConstraintViolationException.class, cause ->
                        assertThat(cause.getConstraintName()).isEqualTo("uq_user_username"));
    }

    @Test
    void rejectsDuplicateOidcIdentity() {
        userRepository.saveAndFlush(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User duplicateIdentityUser = new User(
                "bob", "https://google.com", "123456789012345678901");

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicateIdentityUser))
                .isInstanceOf(DataIntegrityViolationException.class)
                .cause()
                .isInstanceOfSatisfying(ConstraintViolationException.class, cause ->
                        assertThat(cause.getConstraintName()).isEqualTo("uq_user_oidc_identity"));
    }

    @Test
    void deletesUserLikes() {
        User carol = userRepository.save(new User(
                "carol", "https://google.com", "123456789012345678903"));
        User alice = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User bob = userRepository.save(new User(
                "bob", "https://google.com", "123456789012345678902"));
        Painting paintingA = paintingRepository.saveAndFlush(new Painting(carol));
        likeRepository.insertIfAbsent(alice.getId(), paintingA.getId());
        likeRepository.insertIfAbsent(bob.getId(), paintingA.getId());
        entityManager.clear();

        userRepository.deleteById(bob.getId());
        userRepository.flush();
        entityManager.clear();

        assertThat(userRepository.findById(bob.getId())).isEmpty();
        assertThat(likeRepository.findById(new LikeId(bob.getId(), paintingA.getId()))).isEmpty();
        assertThat(userRepository.findById(alice.getId())).isPresent();
        assertThat(userRepository.findById(carol.getId())).isPresent();
        assertThat(paintingRepository.findById(paintingA.getId())).isPresent();
        assertThat(likeRepository.findById(new LikeId(alice.getId(), paintingA.getId()))).isPresent();
        assertThat(likeRepository.countByIdPaintingId(paintingA.getId())).isEqualTo(1);
    }
}
