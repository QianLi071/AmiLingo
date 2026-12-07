package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.module.contest.dto.ContestDtos.NotificationView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** 维护竞赛区通知的 SSE 连接，推送失败时由前端回退到轮询。 */
@Component
public class ContestNotificationStream {

    private static final Logger log = LoggerFactory.getLogger(ContestNotificationStream.class);

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.computeIfAbsent(userId, ignored -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException exception) {
            remove(userId, emitter);
        }
        return emitter;
    }

    public void publish(Long userId, NotificationView notification) {
        List<SseEmitter> connections = emitters.get(userId);
        if (connections == null || connections.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : connections) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(notification));
            } catch (IOException | IllegalStateException exception) {
                log.debug("Dropping closed notification stream for user {}", userId);
                remove(userId, emitter);
            }
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        List<SseEmitter> connections = emitters.get(userId);
        if (connections == null) {
            return;
        }
        connections.remove(emitter);
        if (connections.isEmpty()) {
            emitters.remove(userId, connections);
        }
    }
}