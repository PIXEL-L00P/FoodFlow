package com.foodflow.foodflow_server.dto;

/** One certificate as shown on "My certificates" and on the printable page (never the entity). */
public record CertificateView(Long certificateId, String certificateNumber, String providerName, String foodName,
                              String quantity, String recipientName, String completedOn, String issuedOn) {
}
