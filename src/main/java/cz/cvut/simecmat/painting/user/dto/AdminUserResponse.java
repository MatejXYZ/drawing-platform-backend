package cz.cvut.simecmat.painting.user.dto;

import cz.cvut.simecmat.painting.user.Role;
import cz.cvut.simecmat.painting.user.User;

import java.time.Instant;
import java.util.UUID;

public record AdminUserResponse(UUID id, String username, Role role, Instant registeredAt) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(), user.getUsername(), user.getRole(), user.getRegisteredAt()
        );
    }
}
