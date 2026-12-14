package com.sonora.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Playlist extends BaseEntity {
    private long userId;
    private String name;
    private String description = "";
    private String category = "Personal";
    private String coverUrl = "";
    private boolean isPublic = true;
    private List<Song> songs = new ArrayList<>();

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public boolean isPublic() { return isPublic; }
    public void setPublic(boolean isPublic) { this.isPublic = isPublic; }
    public List<Song> getSongs() { return songs; }
    public void setSongs(List<Song> songs) { this.songs = songs; }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("userId", userId);
        m.put("name", name);
        m.put("description", description);
        m.put("category", category);
        m.put("coverUrl", coverUrl);
        m.put("isPublic", isPublic);
        m.put("songCount", songs.size());
        m.put("songs", songs);
        m.put("createdAt", createdAt != null ? createdAt.toString() : "");
        return m;
    }
}
