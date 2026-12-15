package cz.cvut.simecmat.painting.painting.stroke;

import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.Painting;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

@Getter
@Entity
@Table(name = "strokes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stroke {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "painting", nullable = false)
    private Painting painting;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 7)
    private String color;

    @Column(nullable = false)
    // float type matches PostgreSQL REAL type, which has sufficient accuracy to represent the 0-1 value range
    private float opacity;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<Coordinates> coordinates;

    public Stroke(Painting painting, int position, String color, float opacity, List<Coordinates> coordinates) {
        this.painting = painting;
        this.position = position;
        this.color = color;
        this.opacity = opacity;
        this.coordinates = coordinates;
    }
}
