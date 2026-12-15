package cz.cvut.simecmat.painting.painting.dto;

import java.util.UUID;

public final class PaintingUrls {
    private PaintingUrls() {}

    public static String thumbnail(UUID paintingId) {
        return "/api/paintings/" + paintingId + "/thumbnail";
    }
}
