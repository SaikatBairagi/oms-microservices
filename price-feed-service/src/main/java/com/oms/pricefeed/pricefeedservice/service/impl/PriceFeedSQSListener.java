package com.oms.pricefeed.pricefeedservice.service.impl;

import com.oms.pricefeed.pricefeedservice.service.BucketService;
import com.oms.pricefeed.pricefeedservice.util.PricelistXmlSplitter;
import io.awspring.cloud.sqs.annotation.SqsListener;
import io.awspring.cloud.sqs.listener.acknowledgement.Acknowledgement;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.model.Message;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class PriceFeedSQSListener {

    private static final String MESSAGE_FLOW = "price-feed-entries";

    private final BucketService bucketService;

    @Value("${config.max-line-per-chunk:5}")
    private int maxLinesPerChunk;

    @Value("${aws.s3.price-feed-bucket}")
    private String bucketName;

    @Value("${aws.s3.price-feed-pending-prefix}")
    private String pendingPrefix;

    @SqsListener(value = "${aws.sqs.price-feed-queue}",acknowledgementMode = "MANUAL")
    public void receiveMessage(Message message, Acknowledgement acknowledgement) {
        log.info("Received price feed entries from SQS queue");
        String messageId = message.messageId();

        try{
            List<String> splits = PricelistXmlSplitter.split(message.body(), maxLinesPerChunk);
            log.info("Received message size: {} for MessageID:{}", splits.size(), messageId);
            for(int i = 0; i < splits.size(); i++){
                String key = "%s/%s/chunk-%05d.xml"
                        .formatted(pendingPrefix, messageId, i + 1);
                bucketService.uploadFile(bucketName, key, splits.get(i), "application/xml");
            }
            acknowledgement.acknowledge();
        }catch (Exception e){
            log.error("Error while processing price feed entries from SQS", e);
        }
    }

}
