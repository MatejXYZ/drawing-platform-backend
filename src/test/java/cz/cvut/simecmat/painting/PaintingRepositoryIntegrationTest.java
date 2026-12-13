package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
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
}
