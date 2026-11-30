package com.foodflow.foodflow_server.dto;

/** A finished CSV file: the name the browser saves it as, and its text. */
public record CsvExport(String fileName, String content) {
}
