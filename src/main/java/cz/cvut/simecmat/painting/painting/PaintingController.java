package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.dto.PaintingResponse;
import cz.cvut.simecmat.painting.painting.dto.PaintingSummary;
import cz.cvut.simecmat.painting.pagination.PageResponse;
import cz.cvut.simecmat.painting.painting.dto.ForkPaintingRequest;
import cz.cvut.simecmat.painting.painting.dto.AppendStrokeRequest;
import cz.cvut.simecmat.painting.painting.dto.StrokeResponse;
import cz.cvut.simecmat.painting.painting.dto.StrokePageResponse;
import cz.cvut.simecmat.painting.painting.stroke.StrokeService;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserService;
import cz.cvut.simecmat.painting.user.dto.UserSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.io.InputStream;
import java.io.IOException;

@RestController
@RequestMapping("/api/paintings")
public class PaintingController {
    private final PaintingService paintingService;
    private final UserService userService;
    private final StrokeService strokeService;

    public PaintingController(PaintingService paintingService, UserService userService,
                              StrokeService strokeService) {
        this.paintingService = paintingService;
        this.userService = userService;
        this.strokeService = strokeService;
    }

    @GetMapping
    public PageResponse<PaintingSummary> getPublishedPaintings(
            @SortDefault(sort = {"publishedAt", "id"}, direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return PageResponse.from(paintingService.getPublishedPaintings(pageable));
    }

    @PostMapping("/{paintingId}/forks")
    @ResponseStatus(HttpStatus.CREATED)
    public PaintingResponse forkPainting(@PathVariable UUID paintingId,
                                        @Valid @RequestBody ForkPaintingRequest request) {
        return paintingService.forkPainting(paintingId, userService.getCurrentUser(), request.position());
    }

    @PutMapping(value = "/{paintingId}/thumbnail", consumes = MediaType.IMAGE_PNG_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceThumbnail(@PathVariable UUID paintingId, InputStream body) throws IOException {
        UUID ownerId = userService.getCurrentUser().getId();
        // Read an extra byte to recognize an oversized upload
        byte[] thumbnail = body.readNBytes(PaintingService.MAX_THUMBNAIL_BYTES + 1);
        paintingService.replaceThumbnail(paintingId, ownerId, thumbnail);
    }

    @GetMapping(value = "/{paintingId}/thumbnail", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getThumbnail(@PathVariable UUID paintingId) {
        UUID viewerId = userService.getCurrentUserId();
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                .body(paintingService.getThumbnail(paintingId, viewerId));
    }

    @PostMapping("/{paintingId}/strokes")
    @ResponseStatus(HttpStatus.CREATED)
    public StrokeResponse appendStroke(@PathVariable UUID paintingId,
                                       @Valid @RequestBody AppendStrokeRequest request) {
        UUID userId = userService.getCurrentUser().getId();
        return strokeService.appendStroke(paintingId, userId, request);
    }

    @GetMapping("/{paintingId}/strokes")
    public StrokePageResponse getStrokeHistory(
            @PathVariable UUID paintingId,
            @RequestParam(defaultValue = "0") @Min(0) int afterPosition,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit
    ) {
        UUID viewerId = userService.getCurrentUserId();
        return strokeService.getStrokeHistory(paintingId, viewerId, afterPosition, limit);
    }

    @GetMapping("/{paintingId}")
    public PaintingResponse getPaintingMetadata(@PathVariable UUID paintingId) {
        UUID viewerId = userService.getCurrentUserId();

        return paintingService.getPaintingMetadata(paintingId, viewerId);
    }

    @PostMapping
    public ResponseEntity<PaintingResponse> createBlankPainting() {
        User owner = userService.getCurrentUser();
        Painting painting = paintingService.createBlankPainting(owner);

        return ResponseEntity.status(HttpStatus.CREATED).body(new PaintingResponse(
                painting.getId(),
                UserSummary.from(owner),
                painting.getCreatedAt(),
                painting.getPublishedAt(),
                0,
                null
        ));
    }

    @PostMapping("/{paintingId}/publish")
    public PaintingResponse publishPainting(@PathVariable UUID paintingId) {
        UUID userId = userService.getCurrentUserId();

        paintingService.publish(paintingId, userId);

        return paintingService.getPaintingMetadata(paintingId, userId);
    }
}
