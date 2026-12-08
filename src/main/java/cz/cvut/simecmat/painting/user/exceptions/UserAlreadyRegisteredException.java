package cz.cvut.simecmat.painting.user.exceptions;

public class UserAlreadyRegisteredException extends RuntimeException {
    public UserAlreadyRegisteredException() {
        super("User is already registered!");
    }
}
