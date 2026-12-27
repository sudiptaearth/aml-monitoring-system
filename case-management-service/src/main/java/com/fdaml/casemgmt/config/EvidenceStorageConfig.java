package com.fdaml.casemgmt.config;

import com.fdaml.casemgmt.service.EvidenceObjectStore;
import com.fdaml.casemgmt.service.LocalEvidenceObjectStore;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.core.exception.SdkException;

@Configuration
@ConditionalOnProperty(name = "fdaml.evidence.storage.enabled", havingValue = "true")
public class EvidenceStorageConfig {
    private static final Logger log = LoggerFactory.getLogger(EvidenceStorageConfig.class);

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "fdaml.evidence.storage.type", havingValue = "s3", matchIfMissing = true)
    S3Client evidenceS3(@Value("${fdaml.evidence.storage.endpoint}") URI endpoint,
                        @Value("${fdaml.evidence.storage.access-key}") String accessKey,
                        @Value("${fdaml.evidence.storage.secret-key}") String secretKey) {
        if (accessKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException("Evidence storage credentials are required");
        }
        return S3Client.builder().endpointOverride(endpoint).region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true)
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(30)))
                .build();
    }

    @Bean
    EvidenceObjectStore evidenceObjectStore(ObjectProvider<S3Client> clients,
                                            @Value("${fdaml.evidence.storage.type:s3}") String type,
                                            @Value("${fdaml.evidence.storage.local-path}") String localPath,
                                            @Value("${fdaml.evidence.storage.bucket}") String bucket) {
        if ("local".equals(type)) {
            return new LocalEvidenceObjectStore(localPath);
        }
        if (!"s3".equals(type)) {
            throw new IllegalStateException("Unsupported evidence storage type: " + type);
        }
        S3Client evidenceS3 = clients.getObject();
        if (bucket.isBlank()) throw new IllegalStateException("Evidence storage bucket is required");
        return new EvidenceObjectStore() {
            @Override
            public void put(String key, byte[] bytes) {
                try {
                    evidenceS3.putObject(PutObjectRequest.builder().bucket(bucket).key(key)
                            .contentType("application/octet-stream").build(), RequestBody.fromBytes(bytes));
                } catch (SdkException ex) {
                    log.warn("Evidence storage write failed: {}", ex.getClass().getSimpleName());
                    throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
                }
            }

            @Override
            public byte[] get(String key, int maxBytes) {
                try (var stream = evidenceS3.getObject(GetObjectRequest.builder().bucket(bucket).key(key)
                        .range("bytes=0-" + maxBytes).build())) {
                    byte[] bytes = stream.readNBytes(maxBytes + 1);
                    if (bytes.length > maxBytes) stream.abort();
                    return bytes;
                } catch (SdkException | IOException ex) {
                    log.warn("Evidence storage read failed: {}", ex.getClass().getSimpleName());
                    throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
                }
            }

            @Override
            public void delete(String key) {
                try {
                    evidenceS3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
                } catch (SdkException ex) {
                    log.warn("Evidence storage cleanup failed: {}", ex.getClass().getSimpleName());
                    throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
                }
            }
        };
    }
}
