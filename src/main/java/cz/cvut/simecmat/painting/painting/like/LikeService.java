package cz.cvut.simecmat.painting.painting.like;

import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingService;
import cz.cvut.simecmat.painting.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class LikeService {
    private final LikeRepository likeRepository;
    private final PaintingService paintingService;
    private final UserService userService;

    public LikeService(LikeRepository likeRepository, PaintingService paintingService, UserService userService) {
        this.likeRepository = likeRepository;
        this.paintingService = paintingService;
        this.userService = userService;
    }

    @Transactional
    public void like(UUID paintingId) {
        UUID userId = userService.getCurrentUser().getId();
        Painting painting = paintingService.getPublishedPainting(paintingId);

        // User can't like his own Painting
        if (painting.getOwnerId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Users cannot like their own paintings"
            );
        }

        likeRepository.insertIfAbsent(userId, paintingId);
    }

    @Transactional
    public void unlike(UUID paintingId) {
        UUID userId = userService.getCurrentUser().getId();
        paintingService.getPublishedPainting(paintingId);

        likeRepository.deleteIfPresent(userId, paintingId);
    }

    public long countLikes(UUID paintingId) {
        paintingService.getPublishedPainting(paintingId);
        return likeRepository.countByIdPaintingId(paintingId);
    }
}
