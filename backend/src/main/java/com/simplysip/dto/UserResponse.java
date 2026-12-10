package com.simplysip.dto;

import com.simplysip.model.User;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class UserResponse {

    private final Long id;
    private final String name;
    private final String username;
    private final String signInMethod;
    private final String email;
    private final String photoUrl;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public UserResponse(User user) {
        this.id = user.getId();
        this.name = user.getName();
        this.username = user.getUsername();
        this.signInMethod = "GOOGLE".equalsIgnoreCase(user.getAuthProvider()) ? "google" : "password";
        this.email = user.getEmail();
        this.photoUrl = user.getPhotoUrl();
        this.createdAt = user.getCreatedAt();
        this.updatedAt = user.getUpdatedAt();
    }
}
