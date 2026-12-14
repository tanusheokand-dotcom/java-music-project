package com.sonora;

import com.sonora.model.Song;
import com.sonora.service.MusicApiService;

import java.util.List;

public class ItunesLiveTest {
    public static void main(String[] args) {
        MusicApiService api = new MusicApiService();
        List<Song> songs = api.searchSongs("Coldplay", "US", 5);
        if (songs.isEmpty()) throw new AssertionError("No songs returned from iTunes API.");
        long withPreview = songs.stream().filter(Song::hasPlayablePreview).count();
        System.out.println("iTunes returned " + songs.size() + " songs, " + withPreview + " with valid 30s previewUrl.");
        Song first = songs.get(0);
        System.out.println("Sample: " + first.getTitle() + " - " + first.getArtistName() + " | preview=" + first.getPreviewUrl());
    }
}
