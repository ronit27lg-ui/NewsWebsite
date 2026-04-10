package com.example.news.service;

import com.example.news.entity.UserEntity;
import java.util.List;

public interface UserService {
    void saveUser(UserEntity user);
    List<UserEntity> getAllUsers();
    UserEntity getUserById(Long id);
    UserEntity getUserByEmail(String email);
    void updateUser(UserEntity user); // Match the implementation
    void deleteUser(Long id);
    String generateOTP(); // Required for the verify logic
}