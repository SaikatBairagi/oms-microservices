package com.oms.pricefeed.pricefeedservice.component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class PriceFeedMetrics {

    private final MeterRegistry meterRegistry;
    private final AtomicLong lastMessageAt = new AtomicLong(0);

    public PriceFeedMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        Gauge.builder("oms.price.last.message.age.seconds", lastMessageAt,
                timestamp -> ageInSeconds(timestamp.get()))
                .description("seconds since the last price list MQ message")
                .register(meterRegistry);
    }

    public void event(String flow, String step, String result){
        Counter.builder("oms.price.events")
                .description("Price feed service events")
                .tag("flow", flow)
                .tag("step", step)
                .tag("result", result)
                .register(this.meterRegistry)
                .increment();
    }

    public void messageReceived(String flow){
        lastMessageAt.set(Instant.now().getEpochSecond());
        event(flow, "sqs-message", "messageReceived");
    }

    private double ageInSeconds(long timestamp) {
        return timestamp == 0? -1: Math.max(0, Instant.now().getEpochSecond() - timestamp);
    }

}
