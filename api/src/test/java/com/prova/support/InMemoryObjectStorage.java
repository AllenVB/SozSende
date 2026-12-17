package com.prova.support;

import com.prova.storage.ObjectStorage;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Object storage held in memory; tests "upload" with {@link #put}. */
public class InMemoryObjectStorage implements ObjectStorage {

    private final Map<String, byte[]> objects = new ConcurrentHashMap<>();

    public void put(String key, byte[] bytes) {
        objects.put(key, bytes.clone());
    }

    public boolean contains(String key) {
        return objects.containsKey(key);
    }

    public void clear() {
        objects.clear();
    }

    @Override
    public URI presignPut(String key, String contentType, Duration ttl) {
        return URI.create("http://storage.test/" + key + "?op=put");
    }

    @Override
    public URI presignGet(String key, Duration ttl) {
        return URI.create("http://storage.test/" + key + "?op=get");
    }

    @Override
    public boolean exists(String key) {
        return objects.containsKey(key);
    }

    @Override
    public long size(String key) {
        byte[] bytes = objects.get(key);
        return bytes == null ? -1 : bytes.length;
    }

    @Override
    public void download(String key, Path target) throws IOException {
        byte[] bytes = objects.get(key);
        if (bytes == null) {
            throw new IOException("No such object");
        }
        Files.write(target, bytes);
    }

    @Override
    public void delete(String key) {
        objects.remove(key);
    }

    @Override
    public int deletePrefix(String prefix) {
        var keys = objects.keySet().stream().filter(k -> k.startsWith(prefix)).toList();
        keys.forEach(objects::remove);
        return keys.size();
    }
}
