package com.prova.storage;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

/** S3-compatible object storage for raw recordings. */
public interface ObjectStorage {

    /** Short-lived URL the phone uploads to directly with HTTP PUT (SPEC 3.2). */
    URI presignPut(String key, String contentType, Duration ttl);

    /** Short-lived URL for playing back one's own recording. */
    URI presignGet(String key, Duration ttl);

    boolean exists(String key);

    /** Size in bytes of the stored object, or -1 when it does not exist. */
    long size(String key);

    void download(String key, Path target) throws IOException;

    void delete(String key);

    /** Deletes every object whose key starts with {@code prefix}; returns how many were deleted. */
    int deletePrefix(String prefix);
}
