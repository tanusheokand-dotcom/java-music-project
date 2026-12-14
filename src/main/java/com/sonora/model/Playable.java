package com.sonora.model;

public interface Playable {
    String getTitle();
    String getPreviewUrl();
    int getDurationMs();
    default boolean hasPlayablePreview() {
        return getPreviewUrl() != null && !getPreviewUrl().isBlank();
    }
}
