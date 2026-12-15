package cz.cvut.simecmat.painting.painting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class PaintingPath {
    private PaintingPath() {
    }

    public record Entry(UUID paintingId, int forkPosition) {
        public Entry {
            Objects.requireNonNull(paintingId, "Painting ID is required");
            if (forkPosition < 1) {
                throw new IllegalArgumentException("Fork position must be positive");
            }
        }
    }

    // Entries are ordered from root to direct parent.
    public static List<Entry> parse(String path) {
        if (path == null || path.isEmpty()) {
            return List.of();
        }
        if (!path.endsWith("/")) {
            throw new IllegalArgumentException("Painting path must end with '/'");
        }

        List<Entry> entries = new ArrayList<>();

        String[] segments = path.substring(0, path.length() - 1).split("/", -1);
        for (String segment : segments) {
            int separator = segment.indexOf(':');
            if (separator < 0) {
                throw new IllegalArgumentException("Separator is missing in path entry: " + segment);
            }
            UUID paintingId = UUID.fromString(segment.substring(0, separator));
            int forkPosition = Integer.parseInt(segment.substring(separator + 1));
            entries.add(new Entry(paintingId, forkPosition));
        }
        return List.copyOf(entries);
    }

    public static String serialize(List<Entry> entries) {
        if (entries.isEmpty()) {
            return null;
        }

        StringBuilder path = new StringBuilder();
        for (Entry entry : entries) {
            path
                    .append(entry.paintingId())
                    .append(':')
                    .append(entry.forkPosition())
                    .append('/');
        }
        return path.toString();
    }
}
