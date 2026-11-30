package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.service.DocumentStorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sends an uploaded file to the browser so it opens IN the tab (a photo or PDF), the same way the
 * Flagged accounts page shows verification documents. Used by the dispute pages.
 *   Content-Type        -> image/png, image/jpeg, application/pdf ... (so the browser knows how to show it)
 *   Content-Disposition -> "inline": open it in the browser instead of downloading it
 * The caller has already checked that the viewer may see this file.
 */
final class FileResponses {

    private FileResponses() {
    }

    static ResponseEntity<Resource> inline(DocumentStorageService storage, StoredDocument doc) {
        Path file = storage.resolve(doc.path()); // refuses paths outside the uploads folder
        if (!Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = MediaTypeFactory.getMediaType(file.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        String name = doc.originalName() == null ? file.getFileName().toString() : doc.originalName();
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(name, StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(file));
    }
}
