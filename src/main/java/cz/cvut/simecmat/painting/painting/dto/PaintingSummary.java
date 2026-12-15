package cz.cvut.simecmat.painting.painting.dto;

import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.user.dto.UserSummary;

import java.time.Instant;
import java.util.UUID;

public record PaintingSummary(
        UUID id,
        UserSummary author,
        Instant publishedAt,
        long likeCount,
        String thumbnailUrl
) {
    public static PaintingSummary from(Painting painting, long likeCount) {
        return new PaintingSummary(
                painting.getId(),
                UserSummary.from(painting.getOwner()),
                painting.getPublishedAt(),
                likeCount,
                PaintingUrls.thumbnail(painting.getId())
        );
    }
}
