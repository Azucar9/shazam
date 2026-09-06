package com.shzm.storage;

import com.shzm.common.exception.ShzmException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
@ConditionalOnProperty(name = "shzm.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);

    private final Path rootStorageDir;

    public LocalStorageService(@Value("${shzm.storage.local-dir:./storage/audio}") String storageDir) {
        this.rootStorageDir = Paths.get(storageDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootStorageDir);
            log.info("Initialized local filesystem storage at: {}", this.rootStorageDir);
        } catch (IOException e) {
            throw new ShzmException("Could not initialize local storage directory: " + this.rootStorageDir, e);
        }
    }

    @Override
    public String store(String key, InputStream inputStream, long contentLength, String contentType) {
        try {
            Path targetPath = rootStorageDir.resolve(key).normalize();
            if (!targetPath.startsWith(rootStorageDir)) {
                throw new SecurityException("Cannot store file outside of current storage directory");
            }
            Files.createDirectories(targetPath.getParent());
            Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            log.debug("Stored local audio file at: {}", targetPath);
            return key;
        } catch (IOException e) {
            throw new ShzmException("Failed to store file in local storage: " + key, e);
        }
    }

    @Override
    public InputStream get(String key) {
        try {
            Path targetPath = rootStorageDir.resolve(key).normalize();
            if (!targetPath.startsWith(rootStorageDir) || !Files.exists(targetPath)) {
                throw new FileNotFoundException("Stored audio file not found: " + key);
            }
            return new BufferedInputStream(Files.newInputStream(targetPath));
        } catch (IOException e) {
            throw new ShzmException("Failed to read file from local storage: " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Path targetPath = rootStorageDir.resolve(key).normalize();
            if (targetPath.startsWith(rootStorageDir)) {
                Files.deleteIfExists(targetPath);
                log.debug("Deleted local audio file: {}", targetPath);
            }
        } catch (IOException e) {
            log.warn("Failed to delete local audio file: {}", key, e);
        }
    }
}
