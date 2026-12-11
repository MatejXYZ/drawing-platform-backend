package cz.cvut.simecmat.painting.error;

import cz.cvut.simecmat.painting.user.exceptions.UserAlreadyRegisteredException;
import cz.cvut.simecmat.painting.user.exceptions.UserNotFoundException;
import cz.cvut.simecmat.painting.user.exceptions.UsernameAlreadyExistsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler({UsernameAlreadyExistsException.class, UserAlreadyRegisteredException.class})
    public ProblemDetail handleRegistrationConflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }
}
