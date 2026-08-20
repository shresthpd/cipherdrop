package com.cipherdrop.shared.model;

/**
 * Lifecycle states of a stored file. Owned by the Metadata Service.
 *   AVAILABLE --(claimed on download)--> CLAIMED --(stream done)--> DESTROYED
 *       |
 *       +--(24h TTL fires)--> EXPIRED
 * Once a file leaves AVAILABLE it can never be downloaded again.
 */
public enum FileState {
    AVAILABLE,
    CLAIMED,
    DESTROYED,
    EXPIRED
}
