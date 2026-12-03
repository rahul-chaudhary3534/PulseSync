package com.listeningroom.features.voting.controller;

import com.listeningroom.features.voting.dto.CastVoteRequest;
import com.listeningroom.features.voting.dto.VoteProgressResponse;
import com.listeningroom.features.voting.dto.VotingStatusResponse;
import com.listeningroom.features.voting.service.VotingService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.security.SecurityUtils;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/rooms/{roomId}/votes")
public class VotingController {

    private final VotingService votingService;

    public VotingController(VotingService votingService) {
        this.votingService = votingService;
    }

    @GetMapping
    public ApiResponse<VotingStatusResponse> getVotes(@PathVariable UUID roomId) {
        return ApiResponse.ok(votingService.getVotingStatus(roomId, SecurityUtils.currentUser()));
    }

    @GetMapping("/status")
    public ApiResponse<VotingStatusResponse> getVotingStatus(@PathVariable UUID roomId) {
        return ApiResponse.ok(votingService.getVotingStatus(roomId, SecurityUtils.currentUser()));
    }

    @PostMapping
    public ApiResponse<VoteProgressResponse> castSkipVote(
            @PathVariable UUID roomId,
            @RequestBody(required = false) CastVoteRequest request
    ) {
        return ApiResponse.ok(
                "Skip vote recorded",
                votingService.castSkipVote(roomId, request, SecurityUtils.currentUser())
        );
    }

    @MessageMapping("/rooms/{roomId}/votes")
    public void handleStompVote(
            @DestinationVariable UUID roomId,
            CastVoteRequest request,
            Principal principal
    ) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof AuthenticatedUser user) {
            votingService.castSkipVote(roomId, request, user);
        }
    }
}
