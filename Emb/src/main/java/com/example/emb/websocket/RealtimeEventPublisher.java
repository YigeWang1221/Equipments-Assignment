package com.example.emb.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * Publishes real-time domain events over WebSocket STOMP topics.
 */
@Service
public class RealtimeEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RealtimeEventPublisher.class);

    public static final String TOPIC_BORROWS = "/topic/borrows";
    public static final String TOPIC_EQUIPMENT = "/topic/equipment";
    public static final String TOPIC_EXPORTS = "/topic/exports";
    public static final String TOPIC_MEDIA = "/topic/media";

    private final ObjectProvider<SimpMessagingTemplate> messagingTemplateProvider;

    public RealtimeEventPublisher(ObjectProvider<SimpMessagingTemplate> messagingTemplateProvider) {
        this.messagingTemplateProvider = messagingTemplateProvider;
    }

    public void publish(String destination, String type, String entityId, String status, Map<String, Object> payload) {
        RealtimeEvent event = RealtimeEvent.builder()
                .type(type)
                .entityId(entityId)
                .status(status)
                .payload(payload == null ? Collections.emptyMap() : payload)
                .timestamp(Instant.now())
                .build();
        SimpMessagingTemplate template = messagingTemplateProvider.getIfAvailable();
        if (template == null) {
            log.debug("STOMP broker unavailable, skipping publish to {} [{}]", destination, type);
            return;
        }
        try {
            template.convertAndSend(destination, event);
        } catch (Exception ex) {
            log.warn("Failed to push STOMP event to {}: {}", destination, ex.getMessage());
        }
    }

    public void publishBorrowEvent(String type, Integer borrowId, String status, Map<String, Object> payload) {
        publish(TOPIC_BORROWS, type, String.valueOf(borrowId), status, payload);
    }

    public void publishEquipmentEvent(String type, Integer equipmentId, String status, Map<String, Object> payload) {
        publish(TOPIC_EQUIPMENT, type, String.valueOf(equipmentId), status, payload);
    }

    public void publishExportEvent(String jobId, String status, Map<String, Object> payload) {
        publish(TOPIC_EXPORTS, "EXPORT_" + status, jobId, status, payload);
        publish(TOPIC_EXPORTS + "/" + jobId, "EXPORT_" + status, jobId, status, payload);
    }

    public void publishMediaEvent(String uploadId, String status, Map<String, Object> payload) {
        publish(TOPIC_MEDIA, "MEDIA_" + status, uploadId, status, payload);
    }
}
