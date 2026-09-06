package com.shzm.storage;

import com.shzm.common.exception.ShzmException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.InputStream;

@Service
@ConditionalOnProperty(name = "shzm.storage.type", havingValue = "s3")
public class S3StorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final S3Client s3Client;

    @Value("${shzm.storage.bucket-name:shzm-audio}")
    private String bucketName;

    public S3StorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public String store(String key, InputStream inputStream, long contentLength, String contentType) {
        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .contentType(contentType != null ? contentType : "application/octet-stream")
                    .contentLength(contentLength)
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromInputStream(inputStream, contentLength));
            log.debug("Successfully stored object in S3: bucket={}, key={}", bucketName, key);
            return key;
        } catch (S3Exception ex) {
            log.error("Failed to store object in S3: bucket={}, key={}, error={}", bucketName, key, ex.getMessage());
            throw new ShzmException("Failed to store audio file in object storage", ex);
        }
    }

    @Override
    public InputStream get(String key) {
        try {
            GetObjectRequest getRequest = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            return s3Client.getObject(getRequest);
        } catch (S3Exception ex) {
            log.error("Failed to fetch object from S3: bucket={}, key={}, error={}", bucketName, key, ex.getMessage());
            throw new ShzmException("Failed to retrieve audio file from object storage", ex);
        }
    }

    @Override
    public void delete(String key) {
        try {
            DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteRequest);
            log.debug("Deleted object from S3: bucket={}, key={}", bucketName, key);
        } catch (S3Exception ex) {
            log.error("Failed to delete object from S3: bucket={}, key={}, error={}", bucketName, key, ex.getMessage());
        }
    }
}
