package cz.cvut.simecmat.painting.painting.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ForkPaintingRequest(@NotNull @Min(1) Integer position) {
    @JsonAnySetter
    public void rejectUnknownProperty(String name, Object value) {
        throw new IllegalArgumentException("Unknown fork property: " + name);
    }
}
