package com.cipherdrop.metadata.repository;

import com.cipherdrop.metadata.domain.FileRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface FileRepository extends JpaRepository<FileRecord, UUID> {

    /**
     * Atomic one-time claim. Transitions {@code AVAILABLE -> CLAIMED} only if the
     * file is still available and not expired. The database guarantees exactly
     * one caller can win this update, so concurrent/duplicate downloads cannot
     * both succeed.
     *
     * @return number of rows updated: 1 if the claim was won, 0 otherwise.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update FileRecord f
               set f.state = com.cipherdrop.shared.model.FileState.CLAIMED
             where f.id = :id
               and f.state = com.cipherdrop.shared.model.FileState.AVAILABLE
               and f.expiresAt > :now
            """)
    int claim(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Crypto-shred: clears the envelope key and marks the file destroyed. Safe to
     * call repeatedly (idempotent) &mdash; a row already destroyed is left as is.
     *
     * @return number of rows updated: 1 if this call shredded it, 0 otherwise.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update FileRecord f
               set f.state = com.cipherdrop.shared.model.FileState.DESTROYED,
                   f.envelopeKey = null
             where f.id = :id
               and f.state <> com.cipherdrop.shared.model.FileState.DESTROYED
            """)
    int shred(@Param("id") UUID id);
}
