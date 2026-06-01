package com.membership.feature_user.service.impl;

import com.membership.common.exception.InvalidMembershipOperationException;
import com.membership.common.exception.ResourceNotFoundException;
import com.membership.feature_user.dto.request.CreateUserRequest;
import com.membership.feature_user.dto.response.UserResponse;
import com.membership.feature_user.entity.User;
import com.membership.feature_user.repository.UserRepository;
import com.membership.feature_user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    UserServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        assertEmailNotTaken(request.email());
        return toResponse(userRepository.save(new User(request.email(), request.name())));
    }

    @Override
    public UserResponse getById(Long userId) {
        return toResponse(findUser(userId));
    }

    @Override
    public List<UserResponse> getAll() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    private void assertEmailNotTaken(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new InvalidMembershipOperationException("Email already registered: " + email);
        }
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> ResourceNotFoundException.user(userId));
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}
