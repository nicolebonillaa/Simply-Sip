package com.simplysip.controller;

import com.simplysip.dto.ChangePasswordRequest;
import com.simplysip.dto.CreateUserRequest;
import com.simplysip.dto.FavoriteResponse;
import com.simplysip.dto.UpdateProfileRequest;
import com.simplysip.dto.UserResponse;
import com.simplysip.exception.NotFoundException;
import com.simplysip.model.User;
import com.simplysip.service.FavoriteService;
import com.simplysip.service.ProfilePhotoService;
import com.simplysip.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final FavoriteService favoriteService;
    private final ProfilePhotoService profilePhotoService;

    public UserController(
            UserService userService,
            FavoriteService favoriteService,
            ProfilePhotoService profilePhotoService
    ) {
        this.userService = userService;
        this.favoriteService = favoriteService;
        this.profilePhotoService = profilePhotoService;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(
            @Valid @RequestBody CreateUserRequest request
    ) {
        User saved = userService.create(
                request.getName(),
                request.getEmail(),
                request.getPassword()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(new UserResponse(saved));
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return userService.findByEmail(authentication.getName())
                .map(UserResponse::new)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    @GetMapping("/{id}/favorites")
    public ResponseEntity<List<FavoriteResponse>> getFavorites(
            @PathVariable Long id,
            Authentication authentication
    ) {
        User current = currentUser(authentication);
        if (!current.getId().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(favoriteService.findResponsesByUserId(id));
    }

    @PutMapping("/me")
    public UserResponse updateMe(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return new UserResponse(
                userService.updateProfile(
                        user,
                        request.getName(),
                        request.getUsername()
                )
        );
    }

    @PostMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication
    ) {
        userService.changePassword(
                currentUser(authentication),
                request.getCurrentPassword(),
                request.getNewPassword()
        );
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(Authentication authentication) {
        User user = currentUser(authentication);
        if (user.getPhotoUrl() != null) {
            profilePhotoService.removePhoto(user);
        }
        userService.delete(user.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(
            value = "/me/photo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public UserResponse uploadPhoto(
            @RequestParam("photo") MultipartFile photo,
            Authentication authentication
    ) throws IOException {
        return new UserResponse(
                profilePhotoService.replacePhoto(currentUser(authentication), photo)
        );
    }

    @DeleteMapping("/me/photo")
    public UserResponse removePhoto(Authentication authentication) {
        return new UserResponse(
                profilePhotoService.removePhoto(currentUser(authentication))
        );
    }

    private User currentUser(Authentication authentication) {
        return userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}