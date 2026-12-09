package com.oms.pricefeed.pricefeedservice.service;

public interface BucketService {

    void uploadFile(String bucketName, String key, String content, String contentType);
}
