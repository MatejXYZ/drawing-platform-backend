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
import cz.cvut.simecmat.painting.user.UserService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class UserServiceIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaintingRepository paintingRepository;

    @Autowired
    private StrokeRepository strokeRepository;

    @Autowired
    private LikeRepository likeRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void deletesOwnedPaintingsAndDescendants() {
        User alice = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        User bob = userRepository.save(new User(
                "bob", "https://google.com", "123456789012345678902"));
        Painting paintingA = paintingRepository.save(new Painting(bob));
        Painting paintingB = paintingRepository.save(new Painting(alice));
        Painting paintingC = paintingRepository.save(new Painting(bob));
        Painting paintingD = paintingRepository.save(new Painting(bob));
        Painting paintingE = paintingRepository.save(new Painting(alice));
        Painting paintingF = paintingRepository.save(new Painting(bob));
        paintingRepository.flush();

        String pathB = paintingA.getId() + ":1/";
        String pathC = pathB + paintingB.getId() + ":2/";
        String pathD = pathC + paintingC.getId() + ":3/";
        String pathF = paintingA.getId() + ":2/";
        jdbcTemplate.update("UPDATE paintings SET path = ? WHERE id = ?", pathB, paintingB.getId());
        jdbcTemplate.update("UPDATE paintings SET path = ? WHERE id = ?", pathC, paintingC.getId());
        jdbcTemplate.update("UPDATE paintings SET path = ? WHERE id = ?", pathD, paintingD.getId());
        jdbcTemplate.update("UPDATE paintings SET path = ? WHERE id = ?", pathF, paintingF.getId());

        List<Coordinates> coordinates = List.of(new Coordinates(1, 2));
        Stroke strokeB = strokeRepository.save(new Stroke(
                paintingB, 2, "#123456", 0.5f, coordinates));
        Stroke strokeD = strokeRepository.save(new Stroke(
                paintingD, 4, "#123456", 0.5f, coordinates));
        Stroke strokeF = strokeRepository.save(new Stroke(
                paintingF, 3, "#123456", 0.5f, coordinates));
        strokeRepository.flush();
        likeRepository.insertIfAbsent(bob.getId(), paintingB.getId());
        likeRepository.insertIfAbsent(bob.getId(), paintingE.getId());
        entityManager.clear();

        userService.deleteUser(alice.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(userRepository.findById(alice.getId())).isEmpty();
        assertThat(userRepository.findById(bob.getId())).isPresent();
        assertThat(paintingRepository.findAll()).extracting(Painting::getId)
                .containsExactlyInAnyOrder(paintingA.getId(), paintingF.getId());
        assertThat(strokeRepository.findById(strokeB.getId())).isEmpty();
        assertThat(strokeRepository.findById(strokeD.getId())).isEmpty();
        assertThat(strokeRepository.findById(strokeF.getId())).isPresent();
        assertThat(likeRepository.findById(new LikeId(bob.getId(), paintingB.getId()))).isEmpty();
        assertThat(likeRepository.findById(new LikeId(bob.getId(), paintingE.getId()))).isEmpty();
    }
}
