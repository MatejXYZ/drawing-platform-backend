package cz.cvut.simecmat.painting.painting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PaintingRepository extends JpaRepository<Painting, UUID> {
    // Find paintings by owner.id.
    // Painting's getOwnerId() makes Spring Data interpret findByOwnerId
    // as querying the unmapped ownerId property
    List<Painting> findByOwner_Id(UUID ownerId);

    @Modifying
    @Query("""
            DELETE FROM Painting p
            WHERE p.id = :paintingId OR p.path LIKE CONCAT(:pathPrefix, '%')
            """)
    void deletePaintingAndDescendants(@Param("paintingId") UUID paintingId,
                                      @Param("pathPrefix") String pathPrefix);
}
