package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.StoredDocument;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * Saves the distribution PROOF PHOTOS as files in uploads/proofs/.
 *
 * Same idea as DocumentStorageService (random file names, size limit, the table keeps only the
 * path), but a separate class with its own folder so the two features keep their files apart.
 * Only photos: JPG or PNG, at most 5 MB.
 */
@Service
public class ProofStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png");
    private static final String SUBFOLDER = "proofs";

    private final Path uploadsRoot;

    public ProofStorageService(@Value("${foodflow.uploads.dir:uploads}") String uploadsDir) {
        this.uploadsRoot = Paths.get(uploadsDir).toAbsolutePath().normalize();
    }

    /** @return a message for the page if the photo is missing or not acceptable, or null if it is fine. */
    public String findProblem(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "Please upload a photo as proof";
        }
        if (file.getSize() > MAX_BYTES) {
            return "The photo is too large (maximum 5 MB)";
        }
        if (!ALLOWED_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))) {
            return "Please upload a JPG or PNG photo";
        }
        return null;
    }

    /** Saves the photo under a random name (never the user's file name) and returns where it is. */
    public StoredDocument store(MultipartFile file) throws IOException {
        Path folder = uploadsRoot.resolve(SUBFOLDER);
        Files.createDirectories(folder); // creates uploads/proofs/ the first time

        String storedName = UUID.randomUUID() + "." + extensionOf(file.getOriginalFilename());
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, folder.resolve(storedName));
        }
        String originalName = StringUtils.getFilename(file.getOriginalFilename());
        if (originalName != null && originalName.length() > 255) {
            originalName = originalName.substring(originalName.length() - 255);
        }
        return new StoredDocument(SUBFOLDER + "/" + storedName, originalName);
    }

    /** Removes a saved photo again (used when saving the record fails after the photo was saved). */
    public void delete(StoredDocument photo) {
        if (photo == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(photo.path()));
        } catch (IOException ignored) {
            // A leftover file is harmless; the error shown to the user is what matters.
        }
    }

    /** Turns a stored path back into the real file (the admin proof page, part 10). Never leaves uploads/. */
    public Path resolve(String storedPath) {
        Path file = uploadsRoot.resolve(storedPath).normalize();
        if (!file.startsWith(uploadsRoot)) {
            throw new IllegalArgumentException("Invalid proof path");
        }
        return file;
    }

    private static String extensionOf(String fileName) {
        String ext = StringUtils.getFilenameExtension(fileName);
        return ext == null ? "" : ext.toLowerCase(Locale.ROOT);
    }
}
