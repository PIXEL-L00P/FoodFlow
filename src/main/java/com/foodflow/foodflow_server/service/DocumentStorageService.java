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
 * Saves uploaded verification documents (receipts, letters, certificates) as FILES on the server.
 *
 * Why files and not the database? A photo or PDF can be several MB. Databases are slow and heavy
 * with big binary data, so the file goes into a folder and the table only
 * stores its path. Folder: uploads/verification/ (the uploads/ folder is never committed to Git).
 *
 * Safety rules:
 *   - only PDF, JPG and PNG, at most 5 MB
 *   - the saved name is RANDOM (a UUID), never the user's file name: two "license.pdf" files can't
 *     overwrite each other, and a name like "../../app.jar" can't escape the folder
 */
@Service
public class DocumentStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Set<String> PHOTO_EXTENSIONS = Set.of("jpg", "jpeg", "png");
    private static final String SUBFOLDER = "verification";

    private final Path uploadsRoot;

    /** @Value reads "foodflow.uploads.dir" from application.properties ("uploads" if not set). */
    public DocumentStorageService(@Value("${foodflow.uploads.dir:uploads}") String uploadsDir) {
        this.uploadsRoot = Paths.get(uploadsDir).toAbsolutePath().normalize();
    }

    /** True when the user actually chose a file (an empty file input sends an empty part). */
    public static boolean hasFile(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    /** @return a message for the page if the file is not acceptable, or null if it's fine (or absent). */
    public String findProblem(MultipartFile file) {
        if (!hasFile(file)) {
            return null;
        }
        if (file.getSize() > MAX_BYTES) {
            return "The file is too large (maximum 5 MB)";
        }
        if (!ALLOWED_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))) {
            return "Please upload a PDF, JPG or PNG file";
        }
        return null;
    }

    /**
     * For PHOTOS only (e.g. a dispute's optional photo): JPG or PNG, at most 5 MB.
     * @return a message for the page, or null if it's fine (or no file was chosen)
     */
    public String findPhotoProblem(MultipartFile file) {
        if (!hasFile(file)) {
            return null;
        }
        if (file.getSize() > MAX_BYTES) {
            return "The photo is too large (maximum 5 MB)";
        }
        if (!PHOTO_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))) {
            return "Please upload a JPG or PNG photo";
        }
        return null;
    }

    /** Saves a verification document under uploads/verification/ (registration). */
    public StoredDocument store(MultipartFile file) throws IOException {
        return store(file, SUBFOLDER);
    }

    /**
     * Saves the file under a random name in uploads/<subfolder>/ and returns where it is.
     * Each feature has its own subfolder (verification/, disputes/ ...), so files never mix.
     */
    public StoredDocument store(MultipartFile file, String subfolder) throws IOException {
        Path folder = uploadsRoot.resolve(subfolder);
        Files.createDirectories(folder); // creates the folder the first time

        String storedName = UUID.randomUUID() + "." + extensionOf(file.getOriginalFilename());
        Path target = folder.resolve(storedName);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        }

        // StringUtils.getFilename drops any folder part a browser might send ("C:\docs\x.pdf" -> "x.pdf").
        String originalName = StringUtils.getFilename(file.getOriginalFilename());
        if (originalName != null && originalName.length() > 255) {
            originalName = originalName.substring(originalName.length() - 255);
        }
        return new StoredDocument(subfolder + "/" + storedName, originalName);
    }

    /** Removes a saved file again (used when the registration fails after the file was saved). */
    public void delete(StoredDocument document) {
        if (document == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(document.path()));
        } catch (IOException ignored) {
            // A leftover file is harmless; the registration error is what matters to the user.
        }
    }

    /**
     * Turns a stored path back into the real file location (used by the admin page in part 2).
     * Refuses anything that would point outside the uploads folder.
     */
    public Path resolve(String storedPath) {
        Path file = uploadsRoot.resolve(storedPath).normalize();
        if (!file.startsWith(uploadsRoot)) {
            throw new IllegalArgumentException("Invalid document path");
        }
        return file;
    }

    private static String extensionOf(String fileName) {
        String ext = StringUtils.getFilenameExtension(fileName);
        return ext == null ? "" : ext.toLowerCase(Locale.ROOT);
    }
}
