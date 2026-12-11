package cz.cvut.simecmat.painting.user.exceptions;

public class InvalidUsernameException extends IllegalArgumentException {
    public InvalidUsernameException() {
        super("Username must not be empty and must be at most 100 characters long");
    }
}
