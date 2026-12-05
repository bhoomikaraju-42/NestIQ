package com.hostelfinder.controller;

import com.hostelfinder.model.User;
import com.hostelfinder.exception.BadRequestException;
import com.hostelfinder.exception.ResourceNotFoundException;
import com.hostelfinder.repository.HostelRepository;
import com.hostelfinder.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "User Profile", description = "User profile and preferences management")
public class UserController {

    private final UserRepository userRepository;
    private final HostelRepository hostelRepository;

    private static final ResponseEntity<Map<String, String>> NOT_AUTHENTICATED =
            ResponseEntity.status(401).body(Map.of("message", "Not authenticated"));

    /**
     * The JWT auth filter (see SecurityConfig) sets the authenticated
     * principal's name to the user's email address. We resolve the real
     * logged-in user from that instead of a hardcoded id, so every account
     * sees its own profile rather than always seeing user #1.
     *
     * NOTE: this deliberately uses plain if/Optional checks rather than
     * Optional#map(...).orElseGet(...) chains. Each branch here returns a
     * different generic type (ResponseEntity<User> vs ResponseEntity<Map>),
     * and javac's target-type inference for method-reference/lambda chains
     * on ResponseEntity<?> cannot reconcile those two bounds ("bad return
     * type in lambda expression, inference variable T has incompatible
     * bounds"). Splitting into explicit statements sidesteps that entirely.
     */
    private Optional<User> currentUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return Optional.empty();
        }
        return userRepository.findByEmail(authentication.getName());
    }

    private static String asString(Object value, String field, int maxLength) {
        if (value == null) return null;
        if (!(value instanceof String s)) {
            throw new BadRequestException(field + " must be text");
        }
        if (s.length() > maxLength) {
            throw new BadRequestException(field + " must be at most " + maxLength + " characters");
        }
        return s;
    }

    private static Integer asNonNegativeInt(Object value, String field) {
        if (value == null) return null;
        if (!(value instanceof Number n)) {
            throw new BadRequestException(field + " must be a number");
        }
        int v = n.intValue();
        if (v < 0) {
            throw new BadRequestException(field + " cannot be negative");
        }
        return v;
    }

    @GetMapping("/me")
    @Operation(summary = "Get logged-in user's profile")
    public ResponseEntity<?> getProfile(Authentication authentication) {
        Optional<User> userOpt = currentUser(authentication);
        if (userOpt.isEmpty()) {
            return NOT_AUTHENTICATED;
        }
        return ResponseEntity.ok(userOpt.get());
    }

    @PutMapping("/me")
    @Operation(summary = "Update user profile")
    public ResponseEntity<?> updateProfile(Authentication authentication, @RequestBody Map<String, Object> updates) {
        Optional<User> userOpt = currentUser(authentication);
        if (userOpt.isEmpty()) {
            return NOT_AUTHENTICATED;
        }

        User user = userOpt.get();
        if (updates.containsKey("fullName")) {
            String name = asString(updates.get("fullName"), "fullName", 100);
            if (name == null || name.isBlank()) {
                throw new BadRequestException("fullName cannot be empty");
            }
            user.setFullName(name.trim());
        }
        if (updates.containsKey("phoneNumber"))
            user.setPhoneNumber(asString(updates.get("phoneNumber"), "phoneNumber", 20));
        if (updates.containsKey("preferredCity"))
            user.setPreferredCity(asString(updates.get("preferredCity"), "preferredCity", 100));
        if (updates.containsKey("budgetMin"))
            user.setBudgetMin(asNonNegativeInt(updates.get("budgetMin"), "budgetMin"));
        if (updates.containsKey("budgetMax"))
            user.setBudgetMax(asNonNegativeInt(updates.get("budgetMax"), "budgetMax"));
        if (user.getBudgetMin() != null && user.getBudgetMax() != null
                && user.getBudgetMin() > user.getBudgetMax()) {
            throw new BadRequestException("budgetMin cannot be greater than budgetMax");
        }

        return ResponseEntity.ok(userRepository.save(user));
    }

    @GetMapping("/me/saved")
    @Operation(summary = "Get saved/wishlisted hostels")
    public ResponseEntity<?> getSavedHostels(Authentication authentication) {
        Optional<User> userOpt = currentUser(authentication);
        if (userOpt.isEmpty()) {
            return NOT_AUTHENTICATED;
        }
        return ResponseEntity.ok(Map.of("savedHostelIds", userOpt.get().getSavedHostelIds()));
    }

    @PostMapping("/me/saved/{hostelId}")
    @Operation(summary = "Save a hostel to wishlist")
    public ResponseEntity<?> saveHostel(Authentication authentication, @PathVariable Long hostelId) {
        Optional<User> userOpt = currentUser(authentication);
        if (userOpt.isEmpty()) {
            return NOT_AUTHENTICATED;
        }

        if (!hostelRepository.existsById(hostelId)) {
            throw new ResourceNotFoundException("Hostel not found: " + hostelId);
        }

        User user = userOpt.get();
        if (!user.getSavedHostelIds().contains(hostelId)) {
            user.getSavedHostelIds().add(hostelId);
            userRepository.save(user);
        }
        return ResponseEntity.ok(Map.of("message", "Hostel saved to wishlist"));
    }

    @DeleteMapping("/me/saved/{hostelId}")
    @Operation(summary = "Remove hostel from wishlist")
    public ResponseEntity<?> unsaveHostel(Authentication authentication, @PathVariable Long hostelId) {
        Optional<User> userOpt = currentUser(authentication);
        if (userOpt.isEmpty()) {
            return NOT_AUTHENTICATED;
        }

        User user = userOpt.get();
        user.getSavedHostelIds().remove(hostelId);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "Hostel removed from wishlist"));
    }
}
