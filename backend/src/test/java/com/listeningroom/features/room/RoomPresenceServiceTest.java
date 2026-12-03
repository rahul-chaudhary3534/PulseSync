package com.listeningroom.features.room;

import com.listeningroom.features.room.dto.CreateRoomRequest;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.service.RoomPresenceService;
import com.listeningroom.features.room.service.RoomService;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class RoomPresenceServiceTest {

    @Autowired
    private RoomService roomService;

    @Autowired
    private RoomPresenceService roomPresenceService;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void shouldKeepMembershipActiveOnTemporaryDisconnectAndRestoreOnlineOnReconnect() {
        AuthenticatedUser host = new AuthenticatedUser(UUID.randomUUID(), "Presence Host", false);
        RoomResponse room = roomService.createRoom(
                new CreateRoomRequest("Presence Test Room", null, RoomVisibility.PUBLIC, 10),
                host
        );

        UUID roomId = room.id();
        roomPresenceService.registerConnection("ws-session-1", roomId, host.userId());
        roomPresenceService.registerConnection("ws-session-2", roomId, host.userId());

        // Closing one tab leaves second session active -> still ONLINE
        roomPresenceService.unregisterConnection("ws-session-1", roomId, host.userId());
        Member afterOneClose = memberRepository.findByRoomIdAndUserId(roomId, host.userId()).orElseThrow();
        assertThat(afterOneClose.getConnectionStatus()).isEqualTo(ConnectionStatus.ONLINE);
        assertThat(afterOneClose.getMembershipStatus()).isEqualTo(MembershipStatus.ACTIVE);

        // Closing last session marks OFFLINE but preserves ACTIVE membership
        roomPresenceService.unregisterConnection("ws-session-2", roomId, host.userId());
        Member afterDisconnect = memberRepository.findByRoomIdAndUserId(roomId, host.userId()).orElseThrow();
        assertThat(afterDisconnect.getConnectionStatus()).isEqualTo(ConnectionStatus.OFFLINE);
        assertThat(afterDisconnect.getMembershipStatus()).isEqualTo(MembershipStatus.ACTIVE);

        // Reconnecting restores ONLINE status
        roomPresenceService.registerConnection("ws-session-3", roomId, host.userId());
        Member afterReconnect = memberRepository.findByRoomIdAndUserId(roomId, host.userId()).orElseThrow();
        assertThat(afterReconnect.getConnectionStatus()).isEqualTo(ConnectionStatus.ONLINE);
    }
}
