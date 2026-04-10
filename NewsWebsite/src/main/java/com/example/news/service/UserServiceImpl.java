package com.example.news.service;

import com.example.news.entity.UserEntity;
import com.example.news.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public String generateOTP() {
        Random rand = new Random();
        int number = rand.nextInt(999999);
        return String.format("%06d", number); // Formats to 6 digits (e.g., 005123)
    }

    @Override
    public void saveUser(UserEntity user) {
        // Only check for duplicate emails if it's a NEW user (id is null)
        if (user.getId() == null) {
            UserEntity existingUser = userRepository.findByEmail(user.getEmail());
            if (existingUser != null) {
                throw new RuntimeException("This email is already registered with The Chronicle.");
            }
        }
        userRepository.save(user);
    }

    @Override
    public List<UserEntity> getAllUsers() {
        return userRepository.findAll();
    }

    @Override
    public UserEntity getUserById(Long id) {
        Optional<UserEntity> optional = userRepository.findById(id);
        if (optional.isPresent()) {
            return optional.get();
        } else {
            throw new RuntimeException("User not found for id :: " + id);
        }
    }

    @Override
    public UserEntity getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Override
    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }

    // Consolidated Update Method
    @Override
    public void updateUser(UserEntity user) {
        // save() in Spring Data JPA handles both save and update
        // if the ID is present in the object.
        userRepository.save(user);
    }
}