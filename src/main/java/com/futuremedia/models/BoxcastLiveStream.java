package com.futuremedia.models;

import lombok.Data;

@Data
public class BoxcastLiveStream {

    private boolean live;
    private boolean playable;
    private String status;
    private String message;
    private String broadcastId;
    private String channelId;
    private String name;
    private String description;
    private String previewUrl;
    private String startsAt;
    private String stopsAt;
    private String viewerUrl;
    private String embedUrl;

    public static BoxcastLiveStream unavailable(String message) {
        BoxcastLiveStream stream = new BoxcastLiveStream();
        stream.setLive(false);
        stream.setPlayable(false);
        stream.setStatus("UNAVAILABLE");
        stream.setMessage(message);
        stream.setName("One Africa");
        return stream;
    }
}
