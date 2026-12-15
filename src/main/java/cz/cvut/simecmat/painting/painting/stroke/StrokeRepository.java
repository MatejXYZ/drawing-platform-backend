package cz.cvut.simecmat.painting.painting.stroke;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StrokeRepository extends JpaRepository<Stroke, UUID> {
    boolean existsByPaintingIdAndPosition(UUID paintingId, int position);

    List<Stroke> findByPaintingIdOrderByPositionAsc(UUID paintingId);

    List<Stroke> findByPaintingIdAndPositionGreaterThanOrderByPositionAsc(
            UUID paintingId, int afterPosition, Pageable pageable);

    @Query("""
            SELECT s FROM Stroke s
            WHERE s.painting.id = :paintingId
              AND s.position > :afterPosition
              AND (:upToPosition IS NULL OR s.position <= :upToPosition)
            ORDER BY s.position ASC
            """)
    List<Stroke> findInRange(
            @Param("paintingId") UUID paintingId,
            @Param("afterPosition") int afterPosition,
            @Param("upToPosition") Integer upToPosition,
            Pageable pageable);

    @Query("SELECT MAX(s.position) FROM Stroke s WHERE s.painting.id = :paintingId")
    Integer findHighestPosition(@Param("paintingId") UUID paintingId);
}
