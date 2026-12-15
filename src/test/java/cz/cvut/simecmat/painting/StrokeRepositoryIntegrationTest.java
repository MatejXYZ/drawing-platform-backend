package cz.cvut.simecmat.painting;

import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
import cz.cvut.simecmat.painting.painting.stroke.Stroke;
import cz.cvut.simecmat.painting.painting.stroke.StrokeRepository;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void enforcesStrokePositionUniquenessPerPainting() {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting painting = paintingRepository.save(new Painting(owner));
        Painting otherPainting = paintingRepository.save(new Painting(owner));
        List<Coordinates> coordinates = List.of(new Coordinates(1, 2));
        strokeRepository.save(new Stroke(painting, 1, "#123456", 0.5f, coordinates));
        strokeRepository.save(new Stroke(otherPainting, 1, "#123456", 0.5f, coordinates));
        strokeRepository.flush();

        Stroke duplicate = new Stroke(painting, 1, "#123456", 0.5f, coordinates);

        assertThatThrownBy(() -> strokeRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class)
                .cause()
                .isInstanceOfSatisfying(ConstraintViolationException.class, cause ->
                        assertThat(cause.getConstraintName()).isEqualTo("uq_stroke_painting_position"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveStrokePosition(int position) {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting painting = paintingRepository.saveAndFlush(new Painting(owner));
        Stroke stroke = new Stroke(
                painting, position, "#123456", 0.5f, List.of(new Coordinates(1, 2)));

        assertThatThrownBy(() -> strokeRepository.saveAndFlush(stroke))
                .isInstanceOf(DataIntegrityViolationException.class)
                .cause()
                .isInstanceOfSatisfying(ConstraintViolationException.class, cause ->
                        assertThat(cause.getConstraintName()).isEqualTo("chk_stroke_position"));
    }

    @ParameterizedTest
    @CsvSource({"0, true", "1, true", "-0.01, false", "1.01, false"})
    void enforcesOpacityRange(float opacity, boolean valid) {
        User owner = userRepository.save(new User(
                "alice", "https://google.com", "123456789012345678901"));
        Painting painting = paintingRepository.saveAndFlush(new Painting(owner));
        Stroke stroke = new Stroke(
                painting, 1, "#123456", opacity, List.of(new Coordinates(1, 2)));

        if (valid) {
            Stroke savedStroke = strokeRepository.saveAndFlush(stroke);
            entityManager.clear();

            Stroke loadedStroke = strokeRepository.findById(savedStroke.getId()).orElseThrow();

            assertThat(loadedStroke.getOpacity()).isEqualTo(opacity);
        } else {
            assertThatThrownBy(() -> strokeRepository.saveAndFlush(stroke))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .cause()
                    .isInstanceOfSatisfying(ConstraintViolationException.class, cause ->
                            assertThat(cause.getConstraintName()).isEqualTo("chk_stroke_opacity"));
        }
    }
}
