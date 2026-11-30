package com.foodflow.foodflow_server.dto;

/**
 * An uploaded file after it was saved on the server.
 *
 * @param path         where it is, relative to the uploads folder (e.g. "verification/3f2a....pdf");
 *                     the file name is random, so two users' "license.pdf" never overwrite each other
 * @param originalName the name the user's file had (shown to the administrator)
 */
public record StoredDocument(String path, String originalName) implements java.io.Serializable {
}
