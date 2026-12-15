package cz.cvut.simecmat.painting.painting.like;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.List;

public interface LikeRepository extends JpaRepository<Like, LikeId> {
    @Modifying
    // If the like already exists, do nothing
    @Query(value = """
        INSERT INTO painting_like (user_id, painting_id)
        VALUES (:userId, :paintingId)
        ON CONFLICT (user_id, painting_id) DO NOTHING
        """, nativeQuery = true)
    void insertIfAbsent(
            @Param("userId") UUID userId,
            @Param("paintingId") UUID paintingId
    );

    @Modifying
    @Query(value = """
            DELETE FROM painting_like
            WHERE user_id = :userId
              AND painting_id = :paintingId
            """, nativeQuery = true)
    void deleteIfPresent(
            @Param("userId") UUID userId,
            @Param("paintingId") UUID paintingId
    );

    long countByIdPaintingId(UUID paintingId);

    @Query("""
            SELECT l.id.paintingId AS paintingId, COUNT(l) AS likeCount
            FROM PaintingLike l
            WHERE l.id.paintingId IN :paintingIds
            GROUP BY l.id.paintingId
            """)
    List<PaintingLikeCount> countByPaintingIds(@Param("paintingIds") List<UUID> paintingIds);

    interface PaintingLikeCount {
        UUID getPaintingId();
        long getLikeCount();
    }
}
