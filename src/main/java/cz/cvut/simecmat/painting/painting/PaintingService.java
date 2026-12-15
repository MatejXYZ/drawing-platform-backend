package cz.cvut.simecmat.painting.painting;

import cz.cvut.simecmat.painting.painting.like.LikeRepository;
import cz.cvut.simecmat.painting.painting.stroke.StrokeRepository;
import cz.cvut.simecmat.painting.user.User;
import cz.cvut.simecmat.painting.error.ResourceNotFoundException;
import cz.cvut.simecmat.painting.painting.dto.PaintingResponse;
import cz.cvut.simecmat.painting.painting.dto.DraftSummary;
import cz.cvut.simecmat.painting.painting.dto.PaintingSummary;
import cz.cvut.simecmat.painting.painting.dto.PaintingUrls;
import cz.cvut.simecmat.painting.user.dto.UserSummary;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

@Service
public class PaintingService {
    public static final int MAX_THUMBNAIL_BYTES = 256 * 1024;
    private static final int MAX_THUMBNAIL_DIMENSION = 256;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };
    private final PaintingRepository paintingRepository;
    private final LikeRepository likeRepository;
    private final StrokeRepository strokeRepository;

    public PaintingService(PaintingRepository paintingRepository, LikeRepository likeRepository,
                           StrokeRepository strokeRepository) {
        this.paintingRepository = paintingRepository;
        this.likeRepository = likeRepository;
        this.strokeRepository = strokeRepository;
    }

    @Transactional
    public Painting createBlankPainting(User owner) {
        return paintingRepository.saveAndFlush(new Painting(owner));
    }

    public Page<DraftSummary> getOwnDrafts(UUID ownerId, Pageable pageable) {
        return paintingRepository
                .findByOwner_IdAndPublishedAtIsNull(ownerId, pageable)
                .map(DraftSummary::from);
    }

    public Page<PaintingSummary> getPublishedPaintings(Pageable pageable) {
        Page<Painting> paintings = paintingRepository.findByPublishedAtIsNotNull(pageable);

        List<UUID> paintingIds = paintings.getContent().stream().map(Painting::getId).toList();
        Map<UUID, Long> likeCounts = new HashMap<>();

        if (!paintingIds.isEmpty()) {
            for (LikeRepository.PaintingLikeCount count : likeRepository.countByPaintingIds(paintingIds)) {
                likeCounts.put(count.getPaintingId(), count.getLikeCount());
            }
        }
        return paintings.map(
                painting -> PaintingSummary.from(
                    painting,
                    likeCounts.getOrDefault(painting.getId(), 0L)
                )
        );
    }

    @Transactional
    public PaintingResponse forkPainting(UUID sourceId, User owner, int position) {
        Painting source = getVisiblePainting(sourceId, owner.getId());

        if (!source.isPublished()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only published paintings can be forked");
        }
        if (position < 1 || !strokeRepository.existsByPaintingIdAndPosition(sourceId, position)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Fork position must belong to the source painting");
        }

        List<PaintingPath.Entry> ancestry = new ArrayList<>(PaintingPath.parse(source.getPath()));
        ancestry.add(new PaintingPath.Entry(sourceId, position));
        Painting fork = paintingRepository.saveAndFlush(
                new Painting(owner, PaintingPath.serialize(ancestry)));
        return getPaintingMetadata(fork.getId(), owner.getId());
    }

    @Transactional
    public void replaceThumbnail(UUID paintingId, UUID ownerId, byte[] thumbnail) {
        Painting painting = getPainting(paintingId);
        if (!painting.getOwnerId().equals(ownerId)) {
            throw new ResourceNotFoundException("Painting not found");
        }
        if (painting.getPublishedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Published paintings cannot be edited");
        }

        validateThumbnail(thumbnail);
        painting.replaceThumbnail(thumbnail);
    }

    public byte[] getThumbnail(UUID paintingId, UUID viewerId) {
        Painting painting = getVisiblePainting(paintingId, viewerId);
        if (painting.getThumbnail() == null) {
            throw new ResourceNotFoundException("Thumbnail not found");
        }
        return painting.getThumbnail();
    }

    private void validateThumbnail(byte[] thumbnail) {
        if (thumbnail.length > MAX_THUMBNAIL_BYTES) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    "Thumbnail must not exceed 256 KiB");
        }
        if (thumbnail.length < PNG_SIGNATURE.length
                || !Arrays.equals(PNG_SIGNATURE, Arrays.copyOf(thumbnail, PNG_SIGNATURE.length))) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Thumbnail must be a valid PNG image");
        }

        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(thumbnail))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "Thumbnail must be a valid PNG image");
            }
            ImageReader reader = readers.next();
            try {
                if (!"png".equalsIgnoreCase(reader.getFormatName())) {
                    throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                            "Thumbnail must be a PNG image");
                }
                reader.setInput(input);
                // Inspect dimensions before decoding, to avoid decoding a large image
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_THUMBNAIL_DIMENSION || height > MAX_THUMBNAIL_DIMENSION) {
                    throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                            "Thumbnail dimensions must not exceed 256 x 256 pixels");
                }
                reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Thumbnail must be a valid PNG image", exception);
        }
    }

    public PaintingResponse getPaintingMetadata(UUID paintingId, UUID viewerId) {
        Painting painting = getVisiblePainting(paintingId, viewerId);
        boolean published = painting.getPublishedAt() != null;

        long likeCount = published ? likeRepository.countByIdPaintingId(paintingId) : 0;
        String thumbnailUrl = painting.getThumbnail() == null
                ? null : PaintingUrls.thumbnail(painting.getId());

        return new PaintingResponse(
                painting.getId(),
                UserSummary.from(painting.getOwner()),
                painting.getCreatedAt(),
                painting.getPublishedAt(),
                likeCount,
                thumbnailUrl
        );
    }

    public Painting getVisiblePainting(UUID paintingId, UUID viewerId) {
        Painting painting = getPainting(paintingId);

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
            String pathPrefix = ancestorPath + painting.getId() + ":";
            paintingRepository.deleteAll(
                    paintingRepository.findPaintingAndDescendants(painting.getId(), pathPrefix));
        }
    }

    @Transactional
    public void publish(UUID paintingId, UUID userId) {
        Painting painting = getPainting(paintingId);

        if (!painting.getOwnerId().equals(userId)) {
            throw new ResourceNotFoundException("Painting not found");
        }
        if (painting.isPublished()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Painting is already published"
            );
        }
        if (painting.getThumbnail() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A painting must have a thumbnail before being published"
            );
        }

        painting.publish();
    }

    private Painting getPainting(UUID paintingId) {
        return paintingRepository.findById(paintingId)
                .orElseThrow(() -> new ResourceNotFoundException("Painting not found"));
    }
}
