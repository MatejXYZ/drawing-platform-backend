package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.error.ResourceNotFoundException;
import cz.cvut.simecmat.painting.painting.dto.PaintingResponse;
import cz.cvut.simecmat.painting.user.dto.UserSummary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class PaintingService {
    private final PaintingRepository paintingRepository;
    private final LikeRepository likeRepository;

    public PaintingService(PaintingRepository paintingRepository, LikeRepository likeRepository) {
        this.paintingRepository = paintingRepository;
        this.likeRepository = likeRepository;
    }

    @Transactional
    public Painting createBlankPainting(User owner) {
        return paintingRepository.saveAndFlush(new Painting(owner));
    }

    @Transactional(readOnly = true)
    public PaintingResponse getPaintingMetadata(UUID paintingId, UUID viewerId) {
        Painting painting = getVisiblePainting(paintingId, viewerId);
        boolean published = painting.getPublishedAt() != null;

        long likeCount = published ? likeRepository.countByIdPaintingId(paintingId) : 0;
        String thumbnailUrl = painting.getThumbnail() == null
                ? null : "/api/paintings/" + painting.getId() + "/thumbnail";

        return new PaintingResponse(
                painting.getId(),
                UserSummary.from(painting.getOwner()),
                painting.getCreatedAt(),
                painting.getPublishedAt(),
                likeCount,
                thumbnailUrl
        );
    }

    @Transactional(readOnly = true)
    public Painting getVisiblePainting(UUID paintingId, UUID viewerId) {
        Painting painting = paintingRepository.findById(paintingId)
                .orElseThrow(() -> new ResourceNotFoundException("Painting not found"));

        boolean published = painting.getPublishedAt() != null;
        if (!published && !painting.getOwnerId().equals(viewerId)) {
            throw new ResourceNotFoundException("Painting not found");
        }

        return painting;
    }

    public Painting getPublishedPainting(UUID paintingId) {
        return paintingRepository.findById(paintingId)
                .filter(painting -> painting.getPublishedAt() != null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Published painting not found"
                ));
    }

    @Transactional
    public void deletePaintingsOwnedBy(UUID ownerId) {
        for (Painting painting : paintingRepository.findByOwner_Id(ownerId)) {
            String ancestorPath = painting.getPath() == null ? "" : painting.getPath();
            String pathPrefix = ancestorPath + painting.getId() + "-";
            paintingRepository.deleteAll(
                    paintingRepository.findPaintingAndDescendants(painting.getId(), pathPrefix));
        }
    }
}
