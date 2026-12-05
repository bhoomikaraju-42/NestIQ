package com.hostelfinder.controller;

import com.hostelfinder.dto.HostelDTOs.*;
import com.hostelfinder.service.CurrentUserService;
import com.hostelfinder.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Hostel review management")
public class ReviewController {

    private final ReviewService reviewService;
    private final CurrentUserService currentUserService;

    @GetMapping("/hostel/{hostelId}")
    @Operation(summary = "Get paginated reviews for a hostel")
    public ResponseEntity<Page<ReviewDTO>> getReviews(
            @PathVariable Long hostelId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(reviewService.getReviewsByHostel(hostelId, page, size));
    }

    @PostMapping
    @Operation(summary = "Submit a review (authenticated)")
    public ResponseEntity<ReviewDTO> addReview(
            @Valid @RequestBody ReviewCreateRequest request,
            Authentication authentication
    ) {
        Long userId = currentUserService.requireUser(authentication).getId();
        return ResponseEntity.ok(reviewService.addReview(request, userId));
    }

    @PostMapping("/{id}/helpful")
    @Operation(summary = "Mark a review as helpful")
    public ResponseEntity<Void> markHelpful(@PathVariable Long id) {
        reviewService.markHelpful(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/owner-reply")
    @PreAuthorize("hasAnyRole('ADMIN')")
    @Operation(summary = "Owner replies to a review")
    public ResponseEntity<Void> ownerReply(
            @PathVariable Long id,
            @RequestParam String reply,
            Authentication authentication
    ) {
        Long ownerId = currentUserService.requireUser(authentication).getId();
        reviewService.addOwnerReply(id, reply, ownerId);
        return ResponseEntity.ok().build();
    }
}
