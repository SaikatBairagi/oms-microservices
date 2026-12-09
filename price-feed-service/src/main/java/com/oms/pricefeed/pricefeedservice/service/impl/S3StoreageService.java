package com.oms.pricefeed.pricefeedservice.service.impl;

import com.oms.pricefeed.pricefeedservice.service.BucketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

@Service
@Slf4j
@RequiredArgsConstructor
public class S3StoreageService implements BucketService {

    private final S3Client s3Client;


    @Override
    public void uploadFile(
            String bucketName,
            String key,
            String content,
            String contentType) {
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        PutObjectResponse response = s3Client.putObject(putObjectRequest, RequestBody.fromString(content));

        log.info("File uploaded to S3. bucket={}, key={}, eTag={}",
                bucketName, key, response.eTag());
    }
}
