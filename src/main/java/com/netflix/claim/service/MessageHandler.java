package com.netflix.claim.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

/**
 * Component responsible for handling incoming Pub/Sub messages.
 * Delegates message processing to BatchClaimConsumer.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageHandler {

    private final BatchClaimConsumer batchClaimConsumer;

    /**
     * Service activator that processes incoming messages.
     * Routes messages to batch consumer for processing.
     */
    @ServiceActivator(inputChannel = "claimPollInputChannel")
    public void handleMessage(Message<String> message) {
        log.debug("Received message from subscription, adding to batch");
        batchClaimConsumer.addMessageToBatch(message);
    }
}
