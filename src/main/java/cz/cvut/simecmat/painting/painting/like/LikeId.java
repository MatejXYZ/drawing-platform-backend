package cz.cvut.simecmat.painting.painting.like;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.UUID;

@Embeddable
public record LikeId(
        @Column(name = "user_id")
        UUID userId,

        @Column(name = "painting_id")
        UUID paintingId
) {}