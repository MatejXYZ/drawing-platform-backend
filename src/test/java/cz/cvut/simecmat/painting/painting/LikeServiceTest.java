package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.like.LikeRepository;
import cz.cvut.simecmat.painting.painting.like.LikeService;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    @Mock
    private LikeRepository likeRepository;

    @Mock
    private PaintingService paintingService;

    @Mock
    private UserService userService;

    @Mock
    private User alice;

    @Mock
    private Painting painting;

    private LikeService likeService;

    @BeforeEach
    void setUp() {
        likeService = new LikeService(likeRepository, paintingService, userService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"like", "unlike"})
    void usesCurrentUserForLikeAndUnlike(String operation) {
        UUID paintingA = UUID.randomUUID();
        UUID aliceId = UUID.randomUUID();
        when(userService.getCurrentUser()).thenReturn(alice);
        when(alice.getId()).thenReturn(aliceId);
        when(paintingService.getPublishedPainting(paintingA)).thenReturn(painting);

        if (operation.equals("like")) {
            when(painting.getOwnerId()).thenReturn(UUID.randomUUID());

            likeService.like(paintingA);

            verify(likeRepository).insertIfAbsent(aliceId, paintingA);
        } else {
            likeService.unlike(paintingA);

            verify(likeRepository).deleteIfPresent(aliceId, paintingA);
        }
        verify(paintingService).getPublishedPainting(paintingA);
    }

    @Test
    void rejectsSelfLike() {
        UUID paintingA = UUID.randomUUID();
        UUID aliceId = UUID.randomUUID();
        when(userService.getCurrentUser()).thenReturn(alice);
        when(alice.getId()).thenReturn(aliceId);
        when(paintingService.getPublishedPainting(paintingA)).thenReturn(painting);
        when(painting.getOwnerId()).thenReturn(aliceId);

        assertThatThrownBy(() -> likeService.like(paintingA))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        verifyNoInteractions(likeRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"like", "unlike", "count"})
    void rejectsUnavailablePaintingForLikeOperations(String operation) {
        UUID paintingA = UUID.randomUUID();
        ResponseStatusException failure = new ResponseStatusException(HttpStatus.NOT_FOUND);
        when(paintingService.getPublishedPainting(paintingA)).thenThrow(failure);
        if (!operation.equals("count")) {
            when(userService.getCurrentUser()).thenReturn(alice);
            when(alice.getId()).thenReturn(UUID.randomUUID());
        }

        assertThatThrownBy(() -> {
            switch (operation) {
                case "like" -> likeService.like(paintingA);
                case "unlike" -> likeService.unlike(paintingA);
                case "count" -> likeService.countLikes(paintingA);
            }
        }).isSameAs(failure);

        verifyNoInteractions(likeRepository);
    }

    @Test
    void countsLikesForPublishedPainting() {
        UUID paintingA = UUID.randomUUID();
        when(paintingService.getPublishedPainting(paintingA)).thenReturn(painting);
        when(likeRepository.countByIdPaintingId(paintingA)).thenReturn(7L);

        long count = likeService.countLikes(paintingA);

        assertThat(count).isEqualTo(7);
        verify(paintingService).getPublishedPainting(paintingA);
        verify(likeRepository).countByIdPaintingId(paintingA);
    }
}
