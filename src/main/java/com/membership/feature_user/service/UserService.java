package com.membership.feature_user.service;

import com.membership.feature_user.dto.request.CreateUserRequest;
import com.membership.feature_user.dto.response.UserResponse;

import java.util.List;

public interface UserService {
    UserResponse create(CreateUserRequest request);
    UserResponse getById(Long userId);
    List<UserResponse> getAll();
}
