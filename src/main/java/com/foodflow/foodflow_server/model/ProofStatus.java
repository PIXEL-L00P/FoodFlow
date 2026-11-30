package com.foodflow.foodflow_server.model;

/**
 * Status of a recipient's distribution proof. Used by DistributionProof.
 * The result affects only the RECIPIENT's reputation, never the provider's certificate.
 */
public enum ProofStatus {
    /** Uploaded, waiting for an administrator. */
    PENDING,
    /** Admin accepted it: the recipient's reputationScore goes up. */
    VERIFIED,
    /** Admin refused it: the recipient gets a negative mark. */
    REJECTED
}
