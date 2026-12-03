package com.listeningroom.features.room.controller;

import com.listeningroom.features.room.dto.CreateRoomRequest;
import com.listeningroom.features.room.dto.JoinRoomRequest;
import com.listeningroom.features.room.dto.JoinRoomResponse;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.dto.UpdateRoomRequest;
import com.listeningroom.features.room.service.RoomService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping
    public ApiResponse<List<RoomResponse>> listRooms(
            @RequestParam(name = "scope", defaultValue = "public") String scope
    ) {
        return ApiResponse.ok(roomService.listRooms(scope, SecurityUtils.currentUser()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RoomResponse>> createRoom(@Valid @RequestBody CreateRoomRequest request) {
        RoomResponse created = roomService.createRoom(request, SecurityUtils.currentUser());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Listening room created", created));
    }

    @GetMapping("/{roomId}")
    public ApiResponse<RoomResponse> getRoom(@PathVariable UUID roomId) {
        return ApiResponse.ok(roomService.getRoom(roomId, SecurityUtils.currentUser()));
    }

    @PatchMapping("/{roomId}")
    public ApiResponse<RoomResponse> updateRoom(
            @PathVariable UUID roomId,
            @Valid @RequestBody UpdateRoomRequest request
    ) {
        return ApiResponse.ok(
                "Room settings updated",
                roomService.updateRoom(roomId, request, SecurityUtils.currentUser())
        );
    }

    @PostMapping("/join")
    public ApiResponse<JoinRoomResponse> joinRoom(@RequestBody JoinRoomRequest request) {
        return ApiResponse.ok(
                "Joined listening room",
                roomService.joinRoom(request, SecurityUtils.currentUser())
        );
    }

    @PostMapping("/{roomId}/close")
    public ApiResponse<RoomResponse> closeRoom(@PathVariable UUID roomId) {
        return ApiResponse.ok(
                "Listening room closed",
                roomService.closeRoom(roomId, SecurityUtils.currentUser())
        );
    }
}
