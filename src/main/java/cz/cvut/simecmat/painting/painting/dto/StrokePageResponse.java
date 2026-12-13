package cz.cvut.simecmat.painting.painting.dto;

import java.util.List;

public record StrokePageResponse(List<StrokeResponse> strokes, Integer nextAfterPosition) {
}
