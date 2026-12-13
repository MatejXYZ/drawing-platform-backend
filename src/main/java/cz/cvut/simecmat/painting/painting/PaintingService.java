package cz.cvut.simecmat.painting.painting;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class PaintingService {
    private final PaintingRepository paintingRepository;

    public PaintingService(PaintingRepository paintingRepository) {
        this.paintingRepository = paintingRepository;
    }

    public Painting getPublishedPainting(UUID paintingId) {
        return paintingRepository.findById(paintingId)
                .filter(painting -> painting.getPublishedAt() != null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Published painting not found"
                ));
    }
}
