package cz.cvut.simecmat.painting.painting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PaintingRepository extends JpaRepository<Painting, UUID> {
    // Find paintings by owner.id.
    // Painting's getOwnerId() makes Spring Data interpret findByOwnerId
    // as querying the unmapped ownerId property
    List<Painting> findByOwner_Id(UUID ownerId);

    Page<Painting> findByOwner_IdAndPublishedAtIsNull(UUID ownerId, Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    Page<Painting> findByPublishedAtIsNotNull(Pageable pageable);

    @Query("""
            SELECT p FROM Painting p
            WHERE p.id = :paintingId OR p.path LIKE CONCAT(:pathPrefix, '%')
            """)
    List<Painting> findPaintingAndDescendants(@Param("paintingId") UUID paintingId,
                                             @Param("pathPrefix") String pathPrefix);
}
