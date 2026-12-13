package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.dto.PaintingResponse;
import cz.cvut.simecmat.painting.painting.dto.AppendStrokeRequest;
import cz.cvut.simecmat.painting.painting.dto.StrokeResponse;
import cz.cvut.simecmat.painting.painting.dto.StrokePageResponse;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserService;
import cz.cvut.simecmat.painting.user.dto.UserSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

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
        UUID viewerId = userService.findCurrentUser().map(User::getId).orElse(null);
        return strokeService.getOwnStrokeHistory(paintingId, viewerId, afterPosition, limit);
    }

    @GetMapping("/{paintingId}")
    public PaintingResponse getPaintingMetadata(@PathVariable UUID paintingId) {
        UUID viewerId = userService.findCurrentUser().map(User::getId).orElse(null);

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
}
