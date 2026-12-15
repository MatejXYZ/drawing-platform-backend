package cz.cvut.simecmat.painting.painting.dto;

import cz.cvut.simecmat.painting.painting.Painting;

import java.time.Instant;
import java.util.UUID;

public record DraftSummary(UUID id, Instant createdAt, String thumbnailUrl) {
    public static DraftSummary from(Painting painting) {
        String thumbnailUrl = painting.getThumbnail() == null
                ? null : "/api/paintings/" + painting.getId() + "/thumbnail";
        return new DraftSummary(painting.getId(), painting.getCreatedAt(), thumbnailUrl);
    }
}
