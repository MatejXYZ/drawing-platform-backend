package cz.cvut.simecmat.painting.painting.like;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.util.UUID;

@Entity(name = "PaintingLike")
@Table(name = "painting_like")
public class Like {

    @EmbeddedId
    private LikeId id;

    @Generated(event = EventType.INSERT)
    @Column(nullable = false, updatable = false)
    // This field is for history keeping, not used directly by application
    private Instant createdAt;

    protected Like() {}

    public Like(UUID userId, UUID paintingId) {
        this.id = new LikeId(userId, paintingId);
    }
}
