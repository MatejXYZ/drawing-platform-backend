package cz.cvut.simecmat.painting.user.dto;

import cz.cvut.simecmat.painting.user.Role;
import cz.cvut.simecmat.painting.user.User;

public record UserResponse(String username, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getUsername(), user.getRole());
    }
}
