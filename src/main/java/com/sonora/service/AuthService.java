package com.sonora.service;

import com.sonora.dao.UserDao;
import com.sonora.exception.ConflictException;
import com.sonora.exception.UnauthorizedException;
import com.sonora.model.User;
import com.sonora.util.PasswordUtil;
import com.sonora.util.ValidationUtil;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

public class AuthService {
    private final UserDao userDao;

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    public Map<String, Object> register(String username, String email, String displayName, String password) {
        String cleanUser = ValidationUtil.requireUsername(username);
        String cleanEmail = ValidationUtil.requireEmail(email);
        String cleanDisplay = ValidationUtil.requireNonBlank(displayName == null || displayName.isBlank() ? cleanUser : displayName, "Display name");
        String validPass = ValidationUtil.requirePassword(password);

        if (userDao.findByUsername(cleanUser).isPresent()) {
            throw new ConflictException("That username is already taken.");
        }
        if (userDao.findByEmail(cleanEmail).isPresent()) {
            throw new ConflictException("An account with that email already exists.");
        }

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword(validPass, salt);

        User u = new User();
        u.setUsername(cleanUser);
        u.setEmail(cleanEmail);
        u.setDisplayName(cleanDisplay);
        u.setPasswordSalt(salt);
        u.setPasswordHash(hash);
        u.setAvatarUrl("https://api.dicebear.com/9.x/shapes/svg?seed=" + cleanUser);
        u.setBio("Exploring soundscapes on SONORA.");
        u.setFavouriteGenres("Pop,Indie,Lo-Fi");
        userDao.save(u);

        String token = PasswordUtil.generateToken();
        userDao.createSession(token, u.getId(), Instant.now().plus(30, ChronoUnit.DAYS));
        return Map.of("token", token, "user", u);
    }

    public Map<String, Object> login(String identifier, String password) {
        String id = ValidationUtil.requireNonBlank(identifier, "Username or email");
        String pass = ValidationUtil.requireNonBlank(password, "Password");
        User u = userDao.findByUsernameOrEmail(id)
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials."));
        if (!PasswordUtil.verifyPassword(pass, u.getPasswordSalt(), u.getPasswordHash())) {
            throw new UnauthorizedException("Invalid credentials.");
        }
        String token = PasswordUtil.generateToken();
        userDao.createSession(token, u.getId(), Instant.now().plus(30, ChronoUnit.DAYS));
        return Map.of("token", token, "user", u);
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            userDao.deleteSession(token);
        }
    }

    public Optional<User> findUserByToken(String token) {
        return userDao.findBySessionToken(token);
    }

    public User updateProfile(User user, Map<String, Object> payload) {
        if (payload.containsKey("displayName")) {
            String dn = String.valueOf(payload.get("displayName")).trim();
            if (!dn.isEmpty()) user.setDisplayName(dn);
        }
        if (payload.containsKey("bio")) user.setBio(String.valueOf(payload.get("bio")).trim());
        if (payload.containsKey("avatarUrl")) user.setAvatarUrl(String.valueOf(payload.get("avatarUrl")).trim());
        if (payload.containsKey("favouriteGenres")) user.setFavouriteGenres(String.valueOf(payload.get("favouriteGenres")).trim());
        if (payload.containsKey("favouriteArtists")) user.setFavouriteArtists(String.valueOf(payload.get("favouriteArtists")).trim());
        return userDao.save(user);
    }
}
