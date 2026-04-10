package com.example.news.controller;

import com.example.news.entity.UserEntity;
import com.example.news.service.UserService; // Import the Service Interface
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

@Controller 
public class controller {

    @Autowired
    private UserService userService; // Inject the Service, not the Repository

    // --- PAGE NAVIGATION ---

    @GetMapping("/")
    public String index() {
        return "index"; 
    }

 // This allows both URLs to work for viewing the page
    @GetMapping({"/signup", "/register"})
    public String signup() {
        return "signup"; 
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login"; 
    }

    // --- REGISTRATION & LOGIN (API) ---

    @PostMapping("/register")
    public String registerUser(@Valid @ModelAttribute("user") UserEntity user, 
                               BindingResult result, Model model, HttpSession session, 
                               RedirectAttributes ra) { // Added RedirectAttributes
        if (result.hasErrors()) {
            model.addAttribute("error", result.getFieldError().getDefaultMessage());
            return "signup";
        }

        try {
            String generatedOtp = userService.generateOTP();
            user.setOtp(generatedOtp);
            userService.saveUser(user);

            session.setAttribute("emailForVerification", user.getEmail());
            
            // Use RedirectAttributes so SweetAlert can "catch" them on the next page load
            ra.addFlashAttribute("status", "success");
            ra.addFlashAttribute("displayOtp", generatedOtp);
            ra.addFlashAttribute("message", "Registration recorded. A security Cipher has been issued.");
            
            return "redirect:/verify-otp"; // Changed to redirect
        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage());
            return "signup";
        }
    }
    @GetMapping("/verify-otp")
    public String showVerifyOtpPage() {
        return "verify-otp";
    }
    @PostMapping("/verify-otp")
    public String verifyOtp(@RequestParam("userOtp") String userOtp, 
                            HttpSession session, 
                            Model model) {
        
        // 1. Retrieve the email from session (Make sure this matches /register)
        String email = (String) session.getAttribute("emailForVerification");
        
        // DEBUG: Print to console so you can see if the session is working
        System.out.println("Verifying OTP for email: " + email);

        if (email == null) {
            model.addAttribute("error", "Session expired. Please sign up again.");
            return "verify-otp";
        }

        UserEntity user = userService.getUserByEmail(email);

        if (user != null && user.getOtp() != null && user.getOtp().equals(userOtp)) {
            // SUCCESS
            user.setOtp(null); // Clear OTP so it can't be reused
            userService.updateUser(user);
            
            session.setAttribute("loggedInUser", user);
            session.removeAttribute("emailForVerification"); // Clean up session
            
            return "redirect:/"; 
        } else {
            // FAILURE: Explicitly tell the user the code was wrong
            model.addAttribute("error", "The Cipher entered is incorrect. Access Denied.");
            return "verify-otp";
        }
    }
    @GetMapping("/resend-otp")
    public String resendOtp(HttpSession session, RedirectAttributes ra) {
        // Retrieve the email from the session
        String email = (String) session.getAttribute("emailForVerification");
        
        if (email != null) {
            UserEntity user = userService.getUserByEmail(email);
            if (user != null) {
                // Generate and save the new OTP
                String newOtp = userService.generateOTP();
                user.setOtp(newOtp);
                userService.updateUser(user); 
                
                // Pass the data for SweetAlert to catch
                ra.addFlashAttribute("status", "success");
                ra.addFlashAttribute("message", "A new Cipher has been issued to your email.");
                
                // For development: pass the OTP so you can see it without checking email
                ra.addFlashAttribute("displayOtp", newOtp); 
                
                return "redirect:/verify-otp";
            }
        }
        
        // If session is lost, send an error alert to the signup page
        ra.addFlashAttribute("status", "error");
        ra.addFlashAttribute("message", "Session expired. Please sign up again.");
        return "redirect:/signup"; 
    }

    @PostMapping("/api/login")
    public String loginUser(@RequestParam String email, 
                            @RequestParam String password, 
                            HttpSession session, 
                            Model model) {
        
        UserEntity user = userService.getUserByEmail(email); 
        
        if (user != null && user.getPassword().equals(password)) {
            session.setAttribute("loggedInUser", user);
            
            // Both Admins and Users now redirect to the index page upon success
            return "redirect:/"; 
        }

        // If login fails, send them back to the login page with an error message
        model.addAttribute("error", "Invalid email or password");
        return "login";
    }

    // --- ADMIN MODULE (CRUD) ---

    @GetMapping("/admin/dashboard")
    public String showDashboard(HttpSession session, Model model) {
        UserEntity currentUser = (UserEntity) session.getAttribute("loggedInUser");

        // 1. Check if logged in
        if (currentUser == null) {
            return "redirect:/login";
        }

        // 2. Check if the user is actually an Admin
        if (!currentUser.getEmail().endsWith("@admin.com")) {
            // Redirect non-admins to their profile or home with an error
            return "redirect:/profile"; 
        }

        List<UserEntity> users = userService.getAllUsers();
        model.addAttribute("users", users);
        return "admin-dashboard";
    }
   
    @GetMapping("/admin/delete/{id}")
    public String deleteUser(@PathVariable("id") Long id) {
        // Point #5: DELETE operation
        userService.deleteUser(id);
        return "redirect:/admin/dashboard"; 
    }
    
    @GetMapping("/admin/edit/{id}")
    public String showEditForm(@PathVariable("id") Long id, Model model) {
        // Point #5: READ single record
        UserEntity user = userService.getUserById(id);
        model.addAttribute("user", user);
        return "edit-user"; 
    }

    @PostMapping("/admin/update/{id}")
    public String updateUser(@PathVariable("id") Long id, @ModelAttribute("user") UserEntity user) {
        user.setId(id); // Ensure the ID from the URL is set on the object
        userService.updateUser(user); // Now matches your ServiceImpl
        return "redirect:/admin/dashboard";
    }
    @GetMapping("/profile")
    public String showProfile(HttpSession session, Model model) {
        UserEntity user = (UserEntity) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // ADMIN ONLY DETAILS
        if (user.getEmail().endsWith("@admin.com")) {
            List<UserEntity> allUsers = userService.getAllUsers();
            
            // Minor Detail 1: Total User Count
            model.addAttribute("totalUsers", allUsers.size());
            
            // Minor Detail 2: Who was the last person to join the database?
            if (!allUsers.isEmpty()) {
                // Get the last user in the list (most recent ID)
                UserEntity lastJoined = allUsers.get(allUsers.size() - 1);
                model.addAttribute("lastUserJoined", lastJoined.getName());
            }
        }

        model.addAttribute("user", user);
        return "profile";
    }
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate(); // Destroys the session and removes the loggedInUser
        return "redirect:/login"; // Redirects back to login page
    }
 // --- FORGOT PASSWORD MODULE ---

    @GetMapping("/forgot-password")
    public String showForgotPasswordPage() {
        return "forgot-password"; 
    }

    @PostMapping("/forgot-password")
    public String processForgotPassword(@RequestParam("email") String email, 
                                       HttpSession session, 
                                       RedirectAttributes ra) { // Changed Model to RedirectAttributes
        UserEntity user = userService.getUserByEmail(email);
        
        if (user == null) {
            ra.addFlashAttribute("status", "error");
            ra.addFlashAttribute("message", "No account found with that email address.");
            return "redirect:/forgot-password";
        }

        // Generate and save the recovery Cipher
        String generatedOtp = userService.generateOTP();
        user.setOtp(generatedOtp);
        userService.updateUser(user); 

        // Lock the session to this email for the reset process
        session.setAttribute("resetEmail", email);
        
        // Pass attributes for the SweetAlert on the next page
        ra.addFlashAttribute("status", "success");
        ra.addFlashAttribute("displayOtp", generatedOtp); 
        ra.addFlashAttribute("message", "Recovery Cipher generated. Secure the code for vetting.");

        return "redirect:/verify-reset-otp"; 
    }

    // CRITICAL: Add this method to handle the GET request after the redirect
    @GetMapping("/verify-reset-otp")
    public String showVerifyResetOtpPage() {
        return "verify-reset-otp";
    }

    @PostMapping("/verify-reset-otp")
    public String verifyResetOtp(@RequestParam("userOtp") String userOtp, 
                                 HttpSession session, 
                                 RedirectAttributes ra) {
        String email = (String) session.getAttribute("resetEmail");
        
        if (email == null) {
            ra.addFlashAttribute("status", "error");
            ra.addFlashAttribute("message", "Session expired. Please try again.");
            return "redirect:/forgot-password";
        }

        UserEntity user = userService.getUserByEmail(email);
        
        if (user != null && user.getOtp() != null && user.getOtp().equals(userOtp)) {
            user.setOtp(null);
            userService.updateUser(user);
            return "reset-password-form"; // Proceed to password input
        } else {
            ra.addFlashAttribute("status", "error");
            ra.addFlashAttribute("message", "The Cipher entered is incorrect. Access Denied.");
            return "redirect:/verify-reset-otp";
        }
    }

    @PostMapping("/reset-password")
    public String updatePassword(@RequestParam("newPassword") String newPassword, 
                                 HttpSession session,
                                 RedirectAttributes ra) {
        String email = (String) session.getAttribute("resetEmail");
        
        if (email != null) {
            UserEntity user = userService.getUserByEmail(email);
            if (user != null) {
                user.setPassword(newPassword); 
                userService.updateUser(user);
                session.removeAttribute("resetEmail"); 
                ra.addFlashAttribute("status", "success");
                ra.addFlashAttribute("message", "Credentials updated. You may now enter the system.");
            }
        }
        return "redirect:/login";
    }

    @GetMapping("/resend-reset-otp")
    public String resendResetOtp(HttpSession session, RedirectAttributes ra) {
        String email = (String) session.getAttribute("resetEmail");
        
        if (email != null) {
            UserEntity user = userService.getUserByEmail(email);
            if (user != null) {
                String newOtp = userService.generateOTP(); 
                user.setOtp(newOtp);
                userService.updateUser(user); 
                
                ra.addFlashAttribute("status", "success");
                ra.addFlashAttribute("displayOtp", newOtp);
                ra.addFlashAttribute("message", "A new Recovery Cipher has been issued."); 
                
                return "redirect:/verify-reset-otp";
            }
        }
        
        ra.addFlashAttribute("status", "error");
        ra.addFlashAttribute("message", "Session expired. Please restart the recovery process.");
        return "redirect:/forgot-password"; 
    }
}