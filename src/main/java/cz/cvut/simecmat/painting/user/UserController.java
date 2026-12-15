package cz.cvut.simecmat.painting.user;

import cz.cvut.simecmat.painting.pagination.PageResponse;
import cz.cvut.simecmat.painting.painting.PaintingService;
import cz.cvut.simecmat.painting.painting.dto.DraftSummary;
import cz.cvut.simecmat.painting.user.dto.AdminUserResponse;
import cz.cvut.simecmat.painting.user.dto.UserResponse;
import cz.cvut.simecmat.painting.user.dto.RegisterUserRequest;
import cz.cvut.simecmat.painting.security.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    private final SecurityService securityService;
    private final PaintingService paintingService;

    public UserController(UserService userService,
                          SecurityService securityService,
                          PaintingService paintingService) {
        this.userService = userService;
        this.securityService = securityService;
        this.paintingService = paintingService;
    }

    @GetMapping("/me/paintings")
    public PageResponse<DraftSummary> getOwnDrafts(
            @SortDefault(sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable
    ) {
        UUID ownerId = userService.getCurrentUser().getId();
        return PageResponse.from(paintingService.getOwnDrafts(ownerId, pageable));
    }

    @GetMapping
    public PageResponse<AdminUserResponse> getUsers(
            @SortDefault(sort = "username") Pageable pageable
    ) {
        return PageResponse.from(
            userService.getUsers(pageable).map(AdminUserResponse::from)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserResponse getCurrentUser() {
        User user = userService.getCurrentUser();

        return UserResponse.from(user);
    }

    /**
     * Request and response are passed to the security service to persist the updated
     * authentication after registration, so subsequent requests receive the local user role.
     */
    @PostMapping
    public ResponseEntity<UserResponse> registerUser(
            @RequestBody RegisterUserRequest registration,
            @AuthenticationPrincipal OidcUser principal,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        User user = userService.registerOidcUser(
                Objects.requireNonNull(principal.getIssuer()).toString(),
                principal.getSubject(),
                registration.username()
        );

        securityService.updateAndSaveAuthentication(user, request, response);

        return ResponseEntity.created(URI.create("/api/users/me"))
                .body(UserResponse.from(user));
    }

}
