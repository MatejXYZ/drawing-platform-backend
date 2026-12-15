package cz.cvut.simecmat.painting.painting.dto;

import cz.cvut.simecmat.painting.painting.Coordinates;
import cz.cvut.simecmat.painting.painting.stroke.Stroke;

import java.util.List;
import java.util.UUID;

public record StrokeResponse(
        UUID id,
        int position,
        String color,
        float opacity,
        List<Coordinates> coordinates
) {
    public static StrokeResponse from(Stroke stroke) {
        return new StrokeResponse(stroke.getId(), stroke.getPosition(), stroke.getColor(),
                stroke.getOpacity(), stroke.getCoordinates());
    }
}
