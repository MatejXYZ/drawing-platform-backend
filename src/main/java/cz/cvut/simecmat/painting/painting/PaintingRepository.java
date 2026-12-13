package cz.cvut.simecmat.painting.painting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaintingRepository extends JpaRepository<Painting, UUID> {
}
