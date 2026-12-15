package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.like.LikeId;
import cz.cvut.simecmat.painting.painting.like.LikeRepository;
import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
import cz.cvut.simecmat.painting.painting.stroke.Stroke;
import cz.cvut.simecmat.painting.painting.stroke.StrokeRepository;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class PaintingRepositoryIntegrationTest {

    @Autowired
    private PaintingRepository paintingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StrokeRepository strokeRepository;

    @Autowired
    private LikeRepository likeRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savesAndLoadsRootPainting() {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting savedPainting = paintingRepository.saveAndFlush(new Painting(owner));
        UUID id = savedPainting.getId();
        Instant createdAt = savedPainting.getCreatedAt();
        assertThat(id).isNotNull();
        assertThat(createdAt).isNotNull();
        entityManager.clear();

        Painting loadedPainting = paintingRepository.findById(id).orElseThrow();

        assertThat(loadedPainting.getId()).isEqualTo(id);
        assertThat(loadedPainting.getOwnerId()).isEqualTo(owner.getId());
        assertThat(loadedPainting.getCreatedAt()).isEqualTo(createdAt);
        assertThat(loadedPainting.getPublishedAt()).isNull();
        assertThat(loadedPainting.getPath()).isNull();
        assertThat(loadedPainting.getThumbnail()).isNull();
    }

    @Test
    void savesAndLoadsPaintingMetadata() {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting root = paintingRepository.saveAndFlush(new Painting(owner));
        Painting savedPainting = paintingRepository.saveAndFlush(new Painting(owner));
        UUID id = savedPainting.getId();
        Instant publishedAt = Instant.parse("2026-12-13T12:00:00Z");
        String path = root.getId() + "-1/";
        byte[] thumbnail = {1, 2, 3};

        jdbcTemplate.update("""
                UPDATE paintings SET published_at = ?, path = ?, thumbnail = ? WHERE id = ?
                """, Timestamp.from(publishedAt), path, thumbnail, id);
        entityManager.clear();

        Painting loadedPainting = paintingRepository.findById(id).orElseThrow();

        assertThat(loadedPainting.getPublishedAt()).isEqualTo(publishedAt);
        assertThat(loadedPainting.getPath()).isEqualTo(path);
        assertThat(loadedPainting.getThumbnail()).containsExactly(thumbnail);
    }

    @Test
    void deletesPaintingDependencies() {
        User alice = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User bob = userRepository.save(new User(
                "bob", "https://google.com", "123456789012345678902"));
        Painting paintingA = paintingRepository.save(new Painting(alice));
        Painting paintingB = paintingRepository.save(new Painting(alice));
        List<Coordinates> coordinates = List.of(new Coordinates(1, 2));
        Stroke strokeA = strokeRepository.save(new Stroke(
                paintingA, 1, "#123456", 0.5f, coordinates));
        Stroke strokeB = strokeRepository.save(new Stroke(
                paintingB, 1, "#123456", 0.5f, coordinates));
        strokeRepository.flush();
        likeRepository.insertIfAbsent(bob.getId(), paintingA.getId());
        likeRepository.insertIfAbsent(bob.getId(), paintingB.getId());
        entityManager.clear();

        paintingRepository.deleteById(paintingA.getId());
        paintingRepository.flush();
        entityManager.clear();

        assertThat(paintingRepository.findById(paintingA.getId())).isEmpty();
        assertThat(strokeRepository.findById(strokeA.getId())).isEmpty();
        assertThat(likeRepository.findById(new LikeId(bob.getId(), paintingA.getId()))).isEmpty();
        assertThat(paintingRepository.findById(paintingB.getId())).isPresent();
        assertThat(strokeRepository.findById(strokeB.getId())).isPresent();
        assertThat(likeRepository.findById(new LikeId(bob.getId(), paintingB.getId()))).isPresent();
        assertThat(userRepository.findById(alice.getId())).isPresent();
        assertThat(userRepository.findById(bob.getId())).isPresent();
    }
}
