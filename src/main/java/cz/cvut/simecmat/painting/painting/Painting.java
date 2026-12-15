package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.util.UUID;

@Getter
@Entity
@Table(name = "paintings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Painting {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner", nullable = false)
    private User owner;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column()
    private Instant publishedAt;

    @Column(columnDefinition = "text")
    private String path;

    @Column()
    private byte[] thumbnail;

    public Painting(User owner) {
        this.owner = owner;
    }

    public Painting(User owner, String path) {
        this.owner = owner;
        this.path = path;
    }

    public UUID getOwnerId() {
        return owner.getId();
    }

    public void replaceThumbnail(byte[] thumbnail) {
        this.thumbnail = thumbnail;
    }

    public boolean isPublished() {
        return publishedAt != null;
    }

    public void publish() {
        this.publishedAt = Instant.now();
    }
}
