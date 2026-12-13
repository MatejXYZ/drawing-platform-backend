package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
import cz.cvut.simecmat.painting.painting.Stroke;
import cz.cvut.simecmat.painting.painting.StrokeRepository;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class StrokeRepositoryIntegrationTest {

    @Autowired
    private StrokeRepository strokeRepository;

    @Autowired
    private PaintingRepository paintingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndRetrievesOwnStrokesInPositionOrder() {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting painting = paintingRepository.save(new Painting(owner));
        Painting otherPainting = paintingRepository.save(new Painting(owner));
        List<Coordinates> coordinates = List.of(
                new Coordinates(0.25, 0.5), new Coordinates(1.75, 2.25));

        Stroke second = strokeRepository.save(new Stroke(
                painting, 2, "#654321", 1.0f, List.of(new Coordinates(3, 4))));
        Stroke first = strokeRepository.save(new Stroke(
                painting, 1, "#123456", 0.5f, coordinates));
        Stroke other = strokeRepository.save(new Stroke(
                otherPainting, 1, "#000000", 1.0f, List.of(new Coordinates(5, 6))));
        strokeRepository.flush();
        assertThat(first.getId()).isNotNull();
        assertThat(second.getId()).isNotNull();
        assertThat(other.getId()).isNotNull();
        entityManager.clear();

        List<Stroke> strokes = strokeRepository.findByPaintingIdOrderByPositionAsc(painting.getId());

        assertThat(strokes).extracting(Stroke::getId)
                .containsExactly(first.getId(), second.getId());
        Stroke loadedFirst = strokes.getFirst();
        assertThat(loadedFirst.getPainting().getId()).isEqualTo(painting.getId());
        assertThat(loadedFirst.getPosition()).isEqualTo(1);
        assertThat(loadedFirst.getColor()).isEqualTo("#123456");
        assertThat(loadedFirst.getOpacity()).isEqualTo(0.5f);
        assertThat(loadedFirst.getCoordinates()).containsExactlyElementsOf(coordinates);
    }
}
