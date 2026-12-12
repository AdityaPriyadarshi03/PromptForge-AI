package com.promptforge.security;

import com.promptforge.entity.User;
import com.promptforge.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CurrentUser {

    private final UserRepository userRepository;

    public CurrentUser(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UUID id)) {
            throw new com.promptforge.exception.UnauthorizedException("Not authenticated");
        }
        return userRepository.findById(id)
                .orElseThrow(() -> new com.promptforge.exception.UnauthorizedException("User not found"));
    }

    public UUID getId() {
        return get().getId();
    }
}
