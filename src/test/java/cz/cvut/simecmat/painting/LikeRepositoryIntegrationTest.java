package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.like.LikeId;
import cz.cvut.simecmat.painting.painting.like.LikeRepository;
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

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class LikeRepositoryIntegrationTest {

    @Autowired
    private LikeRepository likeRepository;

    @Autowired
    private PaintingRepository paintingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void storesCountsAndRemovesLikesIdempotently() {
        User alice = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User bob = userRepository.save(new User(
                "bob", "https://google.com", "123456789012345678902"));
        Painting paintingA = paintingRepository.save(new Painting(alice));
        Painting paintingB = paintingRepository.saveAndFlush(new Painting(alice));
        LikeId aliceA = new LikeId(alice.getId(), paintingA.getId());
        LikeId bobA = new LikeId(bob.getId(), paintingA.getId());
        LikeId aliceB = new LikeId(alice.getId(), paintingB.getId());
        assertThat(likeRepository.countByIdPaintingId(paintingA.getId())).isZero();

        likeRepository.insertIfAbsent(alice.getId(), paintingA.getId());
        likeRepository.insertIfAbsent(alice.getId(), paintingA.getId());
        likeRepository.insertIfAbsent(bob.getId(), paintingA.getId());
        likeRepository.insertIfAbsent(alice.getId(), paintingB.getId());
        entityManager.clear();

        assertThat(likeRepository.findById(aliceA)).isPresent();
        assertThat(likeRepository.countByIdPaintingId(paintingA.getId())).isEqualTo(2);
        assertThat(likeRepository.countByIdPaintingId(paintingB.getId())).isEqualTo(1);
        Timestamp createdAt = jdbcTemplate.queryForObject("""
                SELECT created_at FROM painting_like WHERE user_id = ? AND painting_id = ?
                """, Timestamp.class, alice.getId(), paintingA.getId());
        assertThat(createdAt).isNotNull();

        likeRepository.deleteIfPresent(alice.getId(), paintingA.getId());
        likeRepository.deleteIfPresent(alice.getId(), paintingA.getId());
        entityManager.clear();

        assertThat(likeRepository.findById(aliceA)).isEmpty();
        assertThat(likeRepository.findById(bobA)).isPresent();
        assertThat(likeRepository.findById(aliceB)).isPresent();
        assertThat(likeRepository.countByIdPaintingId(paintingA.getId())).isEqualTo(1);
        assertThat(likeRepository.countByIdPaintingId(paintingB.getId())).isEqualTo(1);
    }
}
