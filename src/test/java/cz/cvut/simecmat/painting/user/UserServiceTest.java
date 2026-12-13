package cz.cvut.simecmat.painting.user;

import cz.cvut.simecmat.painting.painting.PaintingService;
import cz.cvut.simecmat.painting.user.exceptions.UserAlreadyRegisteredException;
import cz.cvut.simecmat.painting.user.exceptions.UsernameAlreadyExistsException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaintingService paintingService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, paintingService);
    }

    @Test
    void registersNewOidcUserAsUser() {
        User repositoryResult = new User("alice", "https://google.com", "123456789012345678901");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByOidcIssuerAndOidcSubject(
                "https://google.com", "123456789012345678901")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(repositoryResult);

        User registeredUser = userService.registerOidcUser(
                "https://google.com", "123456789012345678901", "alice");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getUsername()).isEqualTo("alice");
        assertThat(savedUser.getOidcIssuer()).isEqualTo("https://google.com");
        assertThat(savedUser.getOidcSubject()).isEqualTo("123456789012345678901");
        assertThat(savedUser.getRole()).isEqualTo(Role.USER);
        assertThat(registeredUser).isSameAs(repositoryResult);
    }

    @Test
    void rejectsExistingUsername() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.registerOidcUser(
                "https://google.com", "123456789012345678901", "alice"))
                .isInstanceOf(UsernameAlreadyExistsException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsAlreadyRegisteredOidcIdentity() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByOidcIssuerAndOidcSubject(
                "https://google.com", "123456789012345678901")).thenReturn(true);

        assertThatThrownBy(() -> userService.registerOidcUser(
                "https://google.com", "123456789012345678901", "alice"))
                .isInstanceOf(UserAlreadyRegisteredException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @ParameterizedTest
    @MethodSource("invalidOidcIdentities")
    void rejectsInvalidOidcIdentity(String issuer, String subject) {
        assertThatThrownBy(() -> userService.registerOidcUser(issuer, subject, "alice"))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(userRepository);
    }

    @ParameterizedTest
    @MethodSource("invalidUsernames")
    void rejectsInvalidUsername(String username) {
        assertThatThrownBy(() -> userService.registerOidcUser(
                "https://google.com", "123456789012345678901", username))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void acceptsMaximumLengthUsername() {
        String username = "a".repeat(100);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User registeredUser = userService.registerOidcUser(
                "https://google.com", "123456789012345678901", username);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getUsername()).isEqualTo(username);
        assertThat(registeredUser).isSameAs(userCaptor.getValue());
    }

    @ParameterizedTest
    @MethodSource("knownRegistrationConstraints")
    void translatesDatabaseUniquenessErrorsToApplicationExceptions(String constraintName,
                                                 Class<? extends RuntimeException> expectedException) {
        var constraint = new ConstraintViolationException(
                "duplicate registration", new SQLException(), constraintName);
        var failure = new DataIntegrityViolationException(
                "insert failed", new RuntimeException(constraint));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(failure).when(userRepository).flush();

        assertThatThrownBy(() -> userService.registerOidcUser(
                "https://google.com", "123456789012345678901", "alice"))
                .isInstanceOf(expectedException);
    }

    private static Stream<Arguments> knownRegistrationConstraints() {
        return Stream.of(
                Arguments.of("uq_user_username", UsernameAlreadyExistsException.class),
                Arguments.of("uq_user_oidc_identity", UserAlreadyRegisteredException.class)
        );
    }

    @ParameterizedTest
    @MethodSource("otherRegistrationIntegrityFailures")
    void propagatesOtherRegistrationIntegrityFailures(DataIntegrityViolationException failure) {
        when(userRepository.save(any(User.class))).thenThrow(failure);

        assertThatThrownBy(() -> userService.registerOidcUser(
                "https://google.com", "123456789012345678901", "alice"))
                .isSameAs(failure);
    }

    private static Stream<DataIntegrityViolationException> otherRegistrationIntegrityFailures() {
        return Stream.of(
                new DataIntegrityViolationException("unknown constraint",
                        new ConstraintViolationException("constraint failed", new SQLException(), "other_constraint")),
                new DataIntegrityViolationException("unnamed constraint",
                        new ConstraintViolationException("constraint failed", new SQLException(), null)),
                new DataIntegrityViolationException("unrelated integrity failure")
        );
    }

    private static Stream<Arguments> invalidUsernames() {
        return Stream.of(
                Arguments.of((String) null),
                Arguments.of(""),
                Arguments.of("   "),
                Arguments.of("a".repeat(101))
        );
    }

    private static Stream<Arguments> invalidOidcIdentities() {
        return Stream.of(
                Arguments.of(null, "123456789012345678901"),
                Arguments.of("", "123456789012345678901"),
                Arguments.of("   ", "123456789012345678901"),
                Arguments.of("https://google.com", null),
                Arguments.of("https://google.com", ""),
                Arguments.of("https://google.com", "   ")
        );
    }
}
