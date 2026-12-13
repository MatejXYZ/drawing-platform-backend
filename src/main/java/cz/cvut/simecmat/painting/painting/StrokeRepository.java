package cz.cvut.simecmat.painting.painting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StrokeRepository extends JpaRepository<Stroke, UUID> {
    List<Stroke> findByPaintingIdOrderByPositionAsc(UUID paintingId);
}
