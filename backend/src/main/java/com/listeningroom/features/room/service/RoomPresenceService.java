package com.listeningroom.features.room.service;

import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RoomPresenceService {

    private static final Pattern ROOM_MEMBERS_TOPIC =
            Pattern.compile("^/topic/rooms/([0-9a-fA-F-]{36})/members$");

    private final MemberRepository memberRepository;
    private final WebSocketEventPublisher eventPublisher;

    // sessionId -> set of subscribed roomIds
    private final ConcurrentHashMap<String, Set<UUID>> sessionRooms = new ConcurrentHashMap<>();
    // subscriptionId (sessionId + ":" + subId) -> roomId
    private final ConcurrentHashMap<String, UUID> subscriptionRooms = new ConcurrentHashMap<>();
    // (roomId + ":" + userId) -> active sessionIds
    private final ConcurrentHashMap<String, Set<String>> memberSessions = new ConcurrentHashMap<>();

    public RoomPresenceService(MemberRepository memberRepository, WebSocketEventPublisher eventPublisher) {
        this.memberRepository = memberRepository;
        this.eventPublisher = eventPublisher;
    }

    @EventListener
    @Transactional
    public void handleSessionSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String destination = accessor.getDestination();
        String sessionId = accessor.getSessionId();
        AuthenticatedUser user = extractUser(accessor);
        if (destination == null || sessionId == null || user == null) {
            return;
        }

        Matcher matcher = ROOM_MEMBERS_TOPIC.matcher(destination);
        if (!matcher.matches()) {
            return;
        }

        UUID roomId = UUID.fromString(matcher.group(1));
        if (accessor.getSubscriptionId() != null) {
            subscriptionRooms.put(sessionId + ":" + accessor.getSubscriptionId(), roomId);
        }
        registerConnection(sessionId, roomId, user.userId());
    }

    @EventListener
    @Transactional
    public void handleSessionUnsubscribe(SessionUnsubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        String subId = accessor.getSubscriptionId();
        AuthenticatedUser user = extractUser(accessor);
        if (sessionId == null || subId == null || user == null) {
            return;
        }

        UUID roomId = subscriptionRooms.remove(sessionId + ":" + subId);
        if (roomId != null) {
            unregisterConnection(sessionId, roomId, user.userId());
        }
    }

    @EventListener
    @Transactional
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        AuthenticatedUser user = extractUser(accessor);
        if (sessionId == null || user == null) {
            return;
        }

        Set<UUID> rooms = sessionRooms.remove(sessionId);
        subscriptionRooms.keySet().removeIf(k -> k.startsWith(sessionId + ":"));
        if (rooms == null) {
            return;
        }

        for (UUID roomId : rooms) {
            unregisterConnection(sessionId, roomId, user.userId());
        }
    }

    @Transactional
    public void recordHeartbeat(UUID roomId, UUID userId) {
        memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, userId, MembershipStatus.ACTIVE)
                .ifPresent(member -> {
                    Instant now = Instant.now();
                    member.setLastSeenAt(now);
                    if (member.getConnectionStatus() != ConnectionStatus.ONLINE) {
                        member.setConnectionStatus(ConnectionStatus.ONLINE);
                        memberRepository.save(member);
                        publishPresence(roomId, member, "MEMBER_CONNECTED", ConnectionStatus.ONLINE, now);
                    } else {
                        memberRepository.save(member);
                    }
                });
    }

    public void registerConnection(String sessionId, UUID roomId, UUID userId) {
        sessionRooms.computeIfAbsent(sessionId, ignored -> ConcurrentHashMap.newKeySet()).add(roomId);
        String key = roomId + ":" + userId;
        Set<String> sessions = memberSessions.computeIfAbsent(key, ignored -> ConcurrentHashMap.newKeySet());
        boolean wasEmpty = sessions.isEmpty();
        sessions.add(sessionId);

        if (wasEmpty) {
            memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, userId, MembershipStatus.ACTIVE)
                    .ifPresent(member -> {
                        Instant now = Instant.now();
                        member.setLastSeenAt(now);
                        if (member.getConnectionStatus() != ConnectionStatus.ONLINE) {
                            member.setConnectionStatus(ConnectionStatus.ONLINE);
                            memberRepository.save(member);
                            publishPresence(roomId, member, "MEMBER_CONNECTED", ConnectionStatus.ONLINE, now);
                        } else {
                            memberRepository.save(member);
                        }
                    });
        }
    }

    public void unregisterConnection(String sessionId, UUID roomId, UUID userId) {
        Set<UUID> rooms = sessionRooms.get(sessionId);
        if (rooms != null) {
            rooms.remove(roomId);
            if (rooms.isEmpty()) {
                sessionRooms.remove(sessionId);
            }
        }

        String key = roomId + ":" + userId;
        Set<String> sessions = memberSessions.get(key);
        if (sessions == null) {
            return;
        }
        sessions.remove(sessionId);
        if (!sessions.isEmpty()) {
            return;
        }
        memberSessions.remove(key);

        // Temporary WebSocket disconnection marks OFFLINE only; membership remains ACTIVE
        memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, userId, MembershipStatus.ACTIVE)
                .ifPresent(member -> {
                    Instant now = Instant.now();
                    member.setConnectionStatus(ConnectionStatus.OFFLINE);
                    member.setLastSeenAt(now);
                    memberRepository.save(member);
                    publishPresence(roomId, member, "MEMBER_DISCONNECTED", ConnectionStatus.OFFLINE, now);
                });
    }

    private void publishPresence(
            UUID roomId,
            Member member,
            String eventType,
            ConnectionStatus status,
            Instant timestamp
    ) {
        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                eventType,
                Map.of(
                        "memberId", member.getId(),
                        "userId", member.getUserId(),
                        "connectionStatus", status.name(),
                        "lastSeenAt", timestamp.toString()
                )
        );
    }

    private AuthenticatedUser extractUser(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof Authentication auth && auth.getPrincipal() instanceof AuthenticatedUser u) {
            return u;
        }
        return null;
    }
}
