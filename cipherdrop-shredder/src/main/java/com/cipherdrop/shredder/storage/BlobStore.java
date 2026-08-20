package com.cipherdrop.shredder.storage;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.messages.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Blob operations the Shredder needs: delete (space reclamation) and list (for
 * the reconciliation sweep).
 */
@Component
public class BlobStore {

    private static final Logger log = LoggerFactory.getLogger(BlobStore.class);
    private static final String PREFIX = "blobs/";

    private final MinioClient client;
    private final String bucket;

    public BlobStore(MinioClient client,
                     @Value("${cipherdrop.minio.bucket}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    /**
     * Deletes an object. Object deletion is idempotent (deleting a missing key
     * is not an error), so this is safe to call repeatedly. Genuine transient
     * failures propagate so the listener can retry.
     */
    public void delete(String path) throws Exception {
        client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(path).build());
    }

    /** Lists all blob object paths (for reconciliation). */
    public List<String> listBlobPaths() throws Exception {
        List<String> paths = new ArrayList<>();
        Iterable<Result<Item>> results = client.listObjects(ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(PREFIX)
                .recursive(true)
                .build());
        for (Result<Item> r : results) {
            paths.add(r.get().objectName());
        }
        return paths;
    }
}
