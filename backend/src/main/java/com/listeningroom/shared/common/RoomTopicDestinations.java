package com.listeningroom.shared.common;

import java.util.UUID;

public final class RoomTopicDestinations {

    private RoomTopicDestinations() {
    }

    public static String membersTopic(UUID roomId) {
        return "/topic/rooms/" + roomId + "/members";
    }

    public static String playbackTopic(UUID roomId) {
        return "/topic/rooms/" + roomId + "/playback";
    }

    public static String queueTopic(UUID roomId) {
        return "/topic/rooms/" + roomId + "/queue";
    }

    public static String votesTopic(UUID roomId) {
        return "/topic/rooms/" + roomId + "/votes";
    }
}
