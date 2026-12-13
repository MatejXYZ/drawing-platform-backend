package cz.cvut.simecmat.painting.user.dto;

import cz.cvut.simecmat.painting.user.User;

import java.util.UUID;

public record UserSummary(UUID id, String username) {
    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getUsername());
    }
}
