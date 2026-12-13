package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.dto.PaintingResponse;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.user.UserService;
import cz.cvut.simecmat.painting.user.dto.UserSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paintings")
public class PaintingController {
    private final PaintingService paintingService;
    private final UserService userService;

    public PaintingController(PaintingService paintingService, UserService userService) {
        this.paintingService = paintingService;
        this.userService = userService;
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
