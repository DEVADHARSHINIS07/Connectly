package com.connectly.connectly.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "mp4", "webm",
            "pdf", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "mp3", "wav", "ogg", "m4a", "aac"
    );
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp",
            "video/mp4", "video/webm", "application/pdf", "text/plain",
            "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "audio/mpeg", "audio/wav", "audio/ogg", "audio/mp4", "audio/aac", "audio/webm", "application/octet-stream"
    );

    private final Path root;
    private final long maxBytes;

    public FileStorageService(
            @Value("${app.upload.dir:./uploads/connectly}") String directory,
            @Value("${app.upload.max-file-size:104857600}") long maxBytes) {
        this.root = Paths.get(directory).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
        try { Files.createDirectories(root); }
        catch (IOException ex) { throw new IllegalStateException("Cannot initialize upload directory", ex); }
    }

    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Please choose a file");
        if (file.getSize() > maxBytes) throw new IllegalArgumentException("File exceeds the maximum upload size");
        String rawName = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename().replace('\\', '/');
        String original = rawName.substring(rawName.lastIndexOf('/') + 1);
        if (original.isBlank() || original.length() > 255) throw new IllegalArgumentException("File name must contain 1 to 255 characters");
        String extension = extensionOf(original);
        String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) throw new IllegalArgumentException("This file extension is not allowed");
        if (!ALLOWED_TYPES.contains(contentType)) throw new IllegalArgumentException("This file type is not allowed");
        validateSignature(file, extension);
        String key = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path destination = root.resolve(key).normalize();
        if (!destination.startsWith(root)) throw new IllegalArgumentException("Invalid file path");
        try {
            try (var input = file.getInputStream()) {
                Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) { throw new IllegalStateException("Unable to store uploaded file", ex); }
        return new StoredFile(key, original, contentType, file.getSize());
    }

    /** Stores client-encrypted bytes. Content cannot be inspected, so it is always an opaque blob. */
    public StoredFile storeEncrypted(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Please choose a file");
        if (file.getSize() > maxBytes) throw new IllegalArgumentException("File exceeds the maximum upload size");
        String key = UUID.randomUUID().toString().replace("-", "") + ".bin";
        try (var input = file.getInputStream()) {
            Files.copy(input, resolve(key), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) { throw new IllegalStateException("Unable to store uploaded file", ex); }
        return new StoredFile(key, "encrypted.bin", "application/octet-stream", file.getSize());
    }

    public Path resolve(String storageKey) {
        Path path = root.resolve(storageKey).normalize();
        if (!path.startsWith(root) || storageKey.contains("/") || storageKey.contains("\\")) {
            throw new IllegalArgumentException("Invalid attachment reference");
        }
        return path;
    }

    private void validateSignature(MultipartFile file, String extension) {
        try (var input = file.getInputStream()) {
            byte[] b = input.readNBytes(16);
            boolean valid = switch (extension) {
                case "jpg", "jpeg" -> b.length >= 3 && (b[0] & 255) == 0xFF && (b[1] & 255) == 0xD8 && (b[2] & 255) == 0xFF;
                case "png" -> b.length >= 8 && (b[0] & 255) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47;
                case "gif" -> b.length >= 6 && new String(b, 0, 3).equals("GIF");
                case "webp" -> b.length >= 12 && new String(b, 0, 4).equals("RIFF") && new String(b, 8, 4).equals("WEBP");
                case "pdf" -> b.length >= 5 && new String(b, 0, 5).equals("%PDF-");
                case "mp4", "m4a" -> b.length >= 12 && new String(b, 4, 4).equals("ftyp");
                case "webm" -> b.length >= 4 && (b[0] & 255) == 0x1A && (b[1] & 255) == 0x45 && (b[2] & 255) == 0xDF && (b[3] & 255) == 0xA3;
                case "mp3" -> b.length >= 3 && (new String(b, 0, 3).equals("ID3") || ((b[0] & 255) == 0xFF && (b[1] & 0xE0) == 0xE0));
                case "wav" -> b.length >= 12 && new String(b, 0, 4).equals("RIFF") && new String(b, 8, 4).equals("WAVE");
                case "ogg" -> b.length >= 4 && new String(b, 0, 4).equals("OggS");
                case "aac" -> b.length >= 2 && (b[0] & 255) == 0xFF && ((b[1] & 0xF6) == 0xF0);
                case "docx", "xlsx", "pptx" -> b.length >= 4 && b[0] == 'P' && b[1] == 'K';
                case "doc", "xls", "ppt" -> b.length >= 4 && (b[0] & 255) == 0xD0 && (b[1] & 255) == 0xCF;
                case "txt" -> { boolean text = true; for (byte value : b) if (value == 0) { text = false; break; } yield text; }
                default -> false;
            };
            if (!valid) throw new IllegalArgumentException("File content does not match its extension");
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to inspect uploaded file", ex);
        }
    }

    public StoredFile duplicate(String storageKey, String originalName, String contentType, long size) {
        Path source = resolve(storageKey);
        if (!Files.exists(source) || !Files.isRegularFile(source)) throw new IllegalArgumentException("Original attachment file is missing");
        String extension = extensionOf(originalName);
        String key = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path destination = resolve(key);
        try { Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES); }
        catch (IOException ex) { throw new IllegalStateException("Unable to copy forwarded attachment", ex); }
        return new StoredFile(key, originalName, contentType, size);
    }

    public void delete(String storageKey) {
        try { Files.deleteIfExists(resolve(storageKey)); }
        catch (IOException ex) { throw new IllegalStateException("Unable to delete stored file", ex); }
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(String key, String originalName, String contentType, long size) {}
}
