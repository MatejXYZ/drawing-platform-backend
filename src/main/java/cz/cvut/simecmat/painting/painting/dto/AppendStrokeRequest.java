package cz.cvut.simecmat.painting.painting.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

public record AppendStrokeRequest(
        @NotNull @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Float opacity,
        @NotEmpty List<@NotNull @Valid PointRequest> coordinates
) {
    @JsonAnySetter
    public void rejectUnknownProperty(String name, Object value) {
        throw new IllegalArgumentException("Unknown stroke property: " + name);
    }

    public record PointRequest(@NotNull Double x, @NotNull Double y) {
        @JsonAnySetter
        public void rejectUnknownProperty(String name, Object value) {
            throw new IllegalArgumentException("Unknown point property: " + name);
        }
    }
}
