package com.warrantyvault.service;

import com.warrantyvault.dto.RegisterRequest;
import com.warrantyvault.entity.User;
import com.warrantyvault.exception.DuplicateEmailException;
import com.warrantyvault.exception.PasswordMismatchException;
import com.warrantyvault.repository.UserRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void registerUser(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new PasswordMismatchException("Passwords do not match");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        String hashedPassword = passwordEncoder.encode(request.password());
        User user = new User(
                request.firstName().trim(),
                request.lastName().trim(),
                normalizedEmail,
                hashedPassword
        );
        userRepository.save(user);
    }
}
