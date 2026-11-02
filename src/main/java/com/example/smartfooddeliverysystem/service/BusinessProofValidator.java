package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.user.*;
import java.io.*;
import java.nio.file.Files;
import javax.imageio.ImageIO;

public final class BusinessProofValidator {
    private BusinessProofValidator() { }
    public static final long MAX_PROOF_BYTES=10L*1024*1024;
    public static void validate(File file) {
        if (file == null || !file.isFile() || !file.canRead()) throw new IllegalArgumentException("Choose a readable business proof document.");
        if (file.length() == 0 || file.length() > MAX_PROOF_BYTES) throw new IllegalArgumentException("Business proof must be non-empty and no larger than 10 MB.");
        String name = file.getName().toLowerCase(java.util.Locale.ROOT);
        try {
            if (name.endsWith(".pdf")) {
                try (InputStream input = Files.newInputStream(file.toPath())) {
                    if (!java.util.Arrays.equals(input.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                        throw new IllegalArgumentException("The selected file is not a PDF document.");
                }
            } else if (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")) {
                try (var input = ImageIO.createImageInputStream(file)) {
                    var readers = ImageIO.getImageReaders(input);
                    if (!readers.hasNext()) throw new IllegalArgumentException("The selected file is not a supported image.");
                    var reader = readers.next();
                    try {
                        reader.setInput(input);
                        String format = reader.getFormatName();
                        boolean expected = name.endsWith(".png") ? format.equalsIgnoreCase("png") : format.equalsIgnoreCase("jpeg") || format.equalsIgnoreCase("jpg");
                        if (!expected || reader.getWidth(0) <= 0 || reader.getHeight(0) <= 0 || (long)reader.getWidth(0) * reader.getHeight(0) > 40_000_000)
                            throw new IllegalArgumentException("Choose a valid PNG or JPEG image up to 40 megapixels.");
                    } finally { reader.dispose(); }
                }
            } else throw new IllegalArgumentException("Choose a PDF, PNG or JPEG document.");
        } catch (IOException e) { throw new IllegalArgumentException("Could not read the proof document. Choose another file.", e); }
    }
}
