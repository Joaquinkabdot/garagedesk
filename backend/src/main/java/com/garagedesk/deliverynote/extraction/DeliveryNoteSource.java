package com.garagedesk.deliverynote.extraction;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/** An uploaded delivery note: plain text (already OCR'd or exported), an image or a PDF. */
public record DeliveryNoteSource(String filename, String contentType, byte[] content) {

    public static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    public static final String PDF = "application/pdf";

    public static DeliveryNoteSource ofText(String text) {
        return new DeliveryNoteSource("pasted.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8));
    }

    public boolean isText() {
        return contentType != null && (contentType.startsWith("text/") || contentType.equals("application/csv"));
    }

    public boolean isImage() {
        return IMAGE_TYPES.contains(contentType);
    }

    public boolean isPdf() {
        return PDF.equals(contentType);
    }

    public String text() {
        return new String(content, StandardCharsets.UTF_8);
    }
}
