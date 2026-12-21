package com.campusconnect.controller;

import com.campusconnect.domain.Student;
import com.campusconnect.dto.WishlistItemResponse;
import com.campusconnect.security.CurrentUserService;
import com.campusconnect.service.WishlistService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;
    private final CurrentUserService currentUserService;

    public WishlistController(WishlistService wishlistService, CurrentUserService currentUserService) {
        this.wishlistService = wishlistService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<WishlistItemResponse> list() {
        Student student = currentUserService.requireCurrentStudent();
        return wishlistService.listForStudent(student);
    }

    @GetMapping("/count")
    public Map<String, Long> count() {
        Student student = currentUserService.requireCurrentStudent();
        return Map.of("count", wishlistService.countForStudent(student));
    }

    @PostMapping("/{productId}")
    public ResponseEntity<WishlistItemResponse> add(@PathVariable Integer productId) {
        Student student = currentUserService.requireCurrentStudent();
        WishlistItemResponse created = wishlistService.add(student, productId);
        return ResponseEntity.created(URI.create("/api/wishlist/" + productId)).body(created);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Integer productId) {
        Student student = currentUserService.requireCurrentStudent();
        wishlistService.remove(student, productId);
    }
}
