package com.membership.feature_user.controller;

import com.membership.common.dto.ApiResponse;
import com.membership.feature_user.dto.request.CreateUserRequest;
import com.membership.feature_user.dto.response.UserResponse;
import com.membership.feature_user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
class UserController {

    private final UserService userService;

    UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    ResponseEntity<ApiResponse<UserResponse>> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(userService.create(request)));
    }

    @GetMapping
    ResponseEntity<ApiResponse<List<UserResponse>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(userService.getAll()));
    }

    @GetMapping("/{userId}")
    ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getById(userId)));
    }
}
