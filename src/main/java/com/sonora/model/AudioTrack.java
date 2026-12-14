package com.sonora.model;

public abstract class AudioTrack extends BaseEntity implements Playable, Searchable {
    protected String title = "";
    protected String artistName = "";
    protected String artworkUrl = "";
    protected String previewUrl = "";
    protected int durationMs;
    protected String genre = "Pop";

    @Override
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getArtistName() { return artistName; }
    public void setArtistName(String artistName) { this.artistName = artistName; }

    public String getArtworkUrl() { return artworkUrl; }
    public void setArtworkUrl(String artworkUrl) { this.artworkUrl = artworkUrl; }

    @Override
    public String getPreviewUrl() { return previewUrl; }
    public void setPreviewUrl(String previewUrl) { this.previewUrl = previewUrl; }

    @Override
    public int getDurationMs() { return durationMs; }
    public void setDurationMs(int durationMs) { this.durationMs = durationMs; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    @Override
    public boolean matchesQuery(String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.toLowerCase();
        return title.toLowerCase().contains(q)
                || artistName.toLowerCase().contains(q)
                || genre.toLowerCase().contains(q);
    }
}
