package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class PaintingService {
    private final PaintingRepository paintingRepository;

    public PaintingService(PaintingRepository paintingRepository) {
        this.paintingRepository = paintingRepository;
    }

    @Transactional
    public Painting createBlankPainting(User owner) {
        return paintingRepository.saveAndFlush(new Painting(owner));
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
