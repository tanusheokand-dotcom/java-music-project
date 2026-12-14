package com.sonora.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class Song extends AudioTrack {
    private String externalTrackId = "";
    private String albumName = "";
    private String country = "USA";
    private int releaseYear = 2024;

    public String getExternalTrackId() { return externalTrackId; }
    public void setExternalTrackId(String externalTrackId) { this.externalTrackId = externalTrackId; }

    public String getAlbumName() { return albumName; }
    public void setAlbumName(String albumName) { this.albumName = albumName; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public int getReleaseYear() { return releaseYear; }
    public void setReleaseYear(int releaseYear) { this.releaseYear = releaseYear; }

    @Override
    public boolean matchesQuery(String query) {
        if (super.matchesQuery(query)) return true;
        return query != null && albumName.toLowerCase().contains(query.toLowerCase());
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("externalTrackId", externalTrackId);
        m.put("title", title);
        m.put("artistName", artistName);
        m.put("albumName", albumName);
        m.put("artworkUrl", artworkUrl);
        m.put("previewUrl", previewUrl);
        m.put("hasPreview", hasPlayablePreview());
        m.put("durationMs", durationMs);
        m.put("previewDurationSec", hasPlayablePreview() ? 30 : 0);
        m.put("genre", genre);
        m.put("country", country);
        m.put("releaseYear", releaseYear);
        return m;
    }
}
