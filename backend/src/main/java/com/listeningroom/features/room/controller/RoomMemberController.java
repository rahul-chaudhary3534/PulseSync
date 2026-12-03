package com.listeningroom.features.room.controller;

import com.listeningroom.features.room.dto.HandoverHostRequest;
import com.listeningroom.features.room.dto.LeaveRoomResponse;
import com.listeningroom.features.room.dto.MemberResponse;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.dto.UpdateMemberRoleRequest;
import com.listeningroom.features.room.service.HostHandoverService;
import com.listeningroom.features.room.service.RoomMemberService;
import com.listeningroom.features.room.service.RoomPresenceService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rooms/{roomId}")
public class RoomMemberController {

    private final RoomMemberService roomMemberService;
    private final HostHandoverService hostHandoverService;
    private final RoomPresenceService roomPresenceService;

    public RoomMemberController(
            RoomMemberService roomMemberService,
            HostHandoverService hostHandoverService,
            RoomPresenceService roomPresenceService
    ) {
        this.roomMemberService = roomMemberService;
        this.hostHandoverService = hostHandoverService;
        this.roomPresenceService = roomPresenceService;
    }

    @GetMapping("/members")
    public ApiResponse<List<MemberResponse>> getMembers(@PathVariable UUID roomId) {
        return ApiResponse.ok(roomMemberService.getMembers(roomId, SecurityUtils.currentUser()));
    }

    @PatchMapping("/members/{memberId}/role")
    public ApiResponse<MemberResponse> updateMemberRole(
            @PathVariable UUID roomId,
            @PathVariable UUID memberId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ApiResponse.ok(
                "Member role updated",
                roomMemberService.updateMemberRole(roomId, memberId, request, SecurityUtils.currentUser())
        );
    }

    @DeleteMapping("/members/{memberId}")
    public ApiResponse<Void> removeMember(
            @PathVariable UUID roomId,
            @PathVariable UUID memberId
    ) {
        roomMemberService.removeMember(roomId, memberId, SecurityUtils.currentUser());
        return ApiResponse.ok("Member removed from room", null);
    }

    @PostMapping("/host-handover")
    public ApiResponse<RoomResponse> handoverHost(
            @PathVariable UUID roomId,
            @Valid @RequestBody HandoverHostRequest request
    ) {
        return ApiResponse.ok(
                "Host ownership transferred",
                hostHandoverService.handoverHost(roomId, request, SecurityUtils.currentUser())
        );
    }

    @PostMapping("/leave")
    public ApiResponse<LeaveRoomResponse> leaveRoom(@PathVariable UUID roomId) {
        return ApiResponse.ok(
                "Left listening room",
                roomMemberService.leaveRoom(roomId, SecurityUtils.currentUser())
        );
    }

    @MessageMapping("/rooms/{roomId}/presence")
    public void presenceHeartbeat(@DestinationVariable UUID roomId, Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof AuthenticatedUser user) {
            roomPresenceService.recordHeartbeat(roomId, user.userId());
        }
    }
}
