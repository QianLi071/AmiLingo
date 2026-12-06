package com.amilingo.platform.module.career.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Screenshots to read for the interview check, as data URLs. The server does not store them. */
public record ScreeningImageRequest(
        @NotEmpty(message = "Add at least one screenshot.")
        @Size(max = 6, message = "You can upload at most 6 screenshots at a time.")
        List<@Pattern(regexp = "^data:image/(png|jpeg|webp|gif);base64,[A-Za-z0-9+/=]+$",
                message = "Each screenshot must be a PNG, JPEG, WebP or GIF image.")
                @Size(max = 6_000_000, message = "Each screenshot must be smaller than about 4 MB.") String> images
) {
}
