package cz.cvut.simecmat.painting.painting.dto;

import cz.cvut.simecmat.painting.user.dto.UserSummary;

import java.time.Instant;
import java.util.UUID;

public record PaintingResponse(
        UUID id,
        UserSummary author,
        Instant createdAt,
        Instant publishedAt,
        long likeCount,
        String thumbnailUrl
) {
}
