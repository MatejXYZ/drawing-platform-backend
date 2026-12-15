package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.like.LikeRepository;
import cz.cvut.simecmat.painting.painting.stroke.StrokeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaintingServiceTest {

    @Mock
    private PaintingRepository paintingRepository;

    @Mock
    private LikeRepository likeRepository;

    @Mock
    private StrokeRepository strokeRepository;

    @Mock
    private Painting painting;

    private PaintingService paintingService;

    @BeforeEach
    void setUp() {
        paintingService = new PaintingService(paintingRepository, likeRepository, strokeRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"published", "draft", "missing"})
    void getsOnlyPublishedPainting(String state) {
        UUID paintingA = UUID.randomUUID();
        when(paintingRepository.findById(paintingA))
                .thenReturn(state.equals("missing") ? Optional.empty() : Optional.of(painting));
        if (state.equals("published")) {
            when(painting.getPublishedAt()).thenReturn(Instant.parse("2026-12-13T12:00:00Z"));
        }

        if (state.equals("published")) {
            assertThat(paintingService.getPublishedPainting(paintingA)).isSameAs(painting);
        } else {
            assertThatThrownBy(() -> paintingService.getPublishedPainting(paintingA))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        }
    }
}
