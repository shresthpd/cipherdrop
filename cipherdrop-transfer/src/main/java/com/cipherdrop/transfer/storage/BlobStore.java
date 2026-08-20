package com.cipherdrop.transfer.storage;

import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.BucketExistsArgs;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * Thin streaming wrapper over MinIO object storage.
 *
 * <p>Uploads use a fixed part size with unknown total length, so peak memory is
 * bounded by one part regardless of file size &mdash; the "constant memory"
 * guarantee. Downloads return a raw stream the caller pipes straight out.
 */
@Component
public class BlobStore {

    private static final Logger log = LoggerFactory.getLogger(BlobStore.class);

    /** Multipart part size for streaming uploads of unknown length (10 MiB). */
    private static final long PART_SIZE = 10L * 1024 * 1024;
    private static final long UNKNOWN_LENGTH = -1;

    private final MinioClient client;
    private final String bucket;

    public BlobStore(MinioClient client,
                     @Value("${cipherdrop.minio.bucket}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @PostConstruct
    void ensureBucket() throws Exception {
        boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            log.info("Created MinIO bucket '{}'", bucket);
        }
    }

    /** Streams {@code data} into the object at {@code path}. */
    public void put(String path, InputStream data) throws Exception {
        client.putObject(PutObjectArgs.builder()
                .bucket(bucket)
                .object(path)
                .stream(data, UNKNOWN_LENGTH, PART_SIZE)
                .contentType("application/octet-stream")
                .build());
    }

    /** Opens a stream to read the object at {@code path}. Caller must close it. */
    public InputStream get(String path) throws Exception {
        return client.getObject(GetObjectArgs.builder()
                .bucket(bucket)
                .object(path)
                .build());
    }

    /** Permanently removes the object (space reclamation after crypto-shred). */
    public void delete(String path) throws Exception {
        client.removeObject(RemoveObjectArgs.builder()
                .bucket(bucket)
                .object(path)
                .build());
    }
}
