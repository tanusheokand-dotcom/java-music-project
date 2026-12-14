package com.sonora.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class User extends BaseEntity {
    private String username;
    private String email;
    private String displayName;
    private String passwordHash;
    private String passwordSalt;
    private String avatarUrl = "";
    private String bio = "";
    private String favouriteGenres = "Pop,Indie,Lo-Fi";
    private String favouriteArtists = "";

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getPasswordSalt() { return passwordSalt; }
    public void setPasswordSalt(String passwordSalt) { this.passwordSalt = passwordSalt; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getFavouriteGenres() { return favouriteGenres; }
    public void setFavouriteGenres(String favouriteGenres) { this.favouriteGenres = favouriteGenres; }
    public String getFavouriteArtists() { return favouriteArtists; }
    public void setFavouriteArtists(String favouriteArtists) { this.favouriteArtists = favouriteArtists; }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("username", username);
        m.put("email", email);
        m.put("displayName", displayName);
        m.put("avatarUrl", avatarUrl);
        m.put("bio", bio);
        m.put("favouriteGenres", favouriteGenres);
        m.put("favouriteArtists", favouriteArtists);
        m.put("createdAt", createdAt != null ? createdAt.toString() : "");
        return m;
    }
}
