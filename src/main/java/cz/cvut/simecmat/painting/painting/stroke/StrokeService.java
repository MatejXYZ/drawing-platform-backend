package cz.cvut.simecmat.painting.painting.stroke;

import cz.cvut.simecmat.painting.error.ResourceNotFoundException;
import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.Painting;
import cz.cvut.simecmat.painting.painting.PaintingPath;
import cz.cvut.simecmat.painting.painting.PaintingRepository;
import cz.cvut.simecmat.painting.painting.PaintingService;
import cz.cvut.simecmat.painting.painting.dto.AppendStrokeRequest;
import cz.cvut.simecmat.painting.painting.dto.StrokeResponse;
import cz.cvut.simecmat.painting.painting.dto.StrokePageResponse;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.ArrayList;
import java.util.UUID;

@Service
public class StrokeService {
    private final PaintingRepository paintingRepository;
    private final StrokeRepository strokeRepository;
    private final PaintingService paintingService;

    public StrokeService(PaintingRepository paintingRepository, StrokeRepository strokeRepository,
                         PaintingService paintingService) {
        this.paintingRepository = paintingRepository;
        this.strokeRepository = strokeRepository;
        this.paintingService = paintingService;
    }

    public StrokePageResponse getStrokeHistory(
            UUID paintingId,
            UUID viewerId,
            int afterPosition,
            int limit
    ) {
        Painting painting = paintingService.getVisiblePainting(paintingId, viewerId);
        List<Stroke> strokes = new ArrayList<>();
        int targetCount = limit + 1;
        int lowerBound = 0;

        List<PaintingPath.Entry> ancestry = PaintingPath.parse(painting.getPath());
        for (PaintingPath.Entry ancestor : ancestry) {
            if (strokes.size() == targetCount) {
                break;
            }

            int upperBound = ancestor.forkPosition();
            if (upperBound > afterPosition) {
                int queryLowerBound = Math.max(lowerBound, afterPosition);
                int remainingCapacity = targetCount - strokes.size();
                List<Stroke> ancestorStrokes = strokeRepository.findInRange(
                        ancestor.paintingId(),
                        queryLowerBound,
                        upperBound,
                        PageRequest.of(0, remainingCapacity)
                );
                strokes.addAll(ancestorStrokes);
            }
            lowerBound = upperBound;
        }

        if (strokes.size() < targetCount) {
            int queryLowerBound = Math.max(lowerBound, afterPosition);
            int remainingCapacity = targetCount - strokes.size();
            List<Stroke> ownStrokes = strokeRepository.findInRange(
                    paintingId,
                    queryLowerBound,
                    null,
                    PageRequest.of(0, remainingCapacity)
            );
            strokes.addAll(ownStrokes);
        }

        Integer nextAfterPosition = null;
        if (strokes.size() > limit) {
            strokes.removeLast();
            nextAfterPosition = strokes.getLast().getPosition();
        }

        List<StrokeResponse> responses = strokes.stream()
                .map(StrokeResponse::from)
                .toList();

        return new StrokePageResponse(responses, nextAfterPosition);
    }

    @Transactional
    public StrokeResponse appendStroke(UUID paintingId, UUID userId, AppendStrokeRequest request) {
        Painting painting = paintingRepository.findById(paintingId)
                .orElseThrow(() -> new ResourceNotFoundException("Painting not found"));

        if (painting.getPublishedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published paintings cannot be edited");
        }
        if (!painting.getOwnerId().equals(userId)) {
            throw new ResourceNotFoundException("Painting not found");
        }

        // Temporary until path is developed
        if (painting.getPath() != null && !painting.getPath().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Not available yet");
        }

        Integer highestPosition = strokeRepository.findHighestPosition(paintingId);
        if (highestPosition != null && highestPosition == Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No further stroke positions available");
        }

        int nextPosition = highestPosition == null ? 1 : highestPosition + 1;
        List<Coordinates> coordinates = request.coordinates().stream()
                .map(point -> new Coordinates(point.x(), point.y()))
                .toList();
        Stroke stroke = new Stroke(painting, nextPosition, request.color(), request.opacity(), coordinates);

        try {
            return StrokeResponse.from(strokeRepository.saveAndFlush(stroke));
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception;
            while (cause != null) {
                if (cause instanceof ConstraintViolationException violation
                        && "uq_stroke_painting_position".equals(violation.getConstraintName())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "A stroke already occupies the next position", exception);
                }
                cause = cause.getCause();
            }
            throw exception;
        }
    }
}
