package com.hostelfinder.service;

import com.hostelfinder.dto.BookingDTOs.*;
import com.hostelfinder.exception.BadRequestException;
import com.hostelfinder.exception.ResourceNotFoundException;
import com.hostelfinder.model.*;
import com.hostelfinder.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class BookingService {

    private static final int MAX_PAGE_SIZE = 50;

    private final BookingRepository bookingRepository;
    private final HostelRepository hostelRepository;
    private final UserRepository userRepository;

    @Transactional
    public BookingResponse createBooking(BookingCreateRequest req, Long userId) {
        // Row lock: two people booking the last room at the same time cannot both succeed.
        Hostel hostel = hostelRepository.findByIdForUpdate(req.getHostelId())
                .orElseThrow(() -> new ResourceNotFoundException("Hostel not found: " + req.getHostelId()));

        if (Boolean.FALSE.equals(hostel.getIsActive())) {
            throw new BadRequestException("This listing is no longer available.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        if (hostel.getAvailableRooms() == null || hostel.getAvailableRooms() <= 0) {
            throw new BadRequestException("No rooms available at this hostel.");
        }

        if (req.getCheckOutDate() != null && !req.getCheckOutDate().isAfter(req.getCheckInDate())) {
            throw new BadRequestException("Check-out date must be after the check-in date.");
        }

        // Compute total amount
        int months = req.getDurationMonths() != null ? req.getDurationMonths() : 1;
        BigDecimal total = hostel.getPricePerMonth().multiply(BigDecimal.valueOf(months));
        BigDecimal deposit = hostel.getSecurityDeposit() != null ? hostel.getSecurityDeposit() : BigDecimal.ZERO;

        Booking booking = Booking.builder()
                .user(user)
                .hostel(hostel)
                .roomType(req.getRoomType())
                .checkInDate(req.getCheckInDate())
                .checkOutDate(req.getCheckOutDate())
                .durationMonths(months)
                .status(Booking.BookingStatus.PENDING)
                .totalAmount(total)
                .securityDepositPaid(deposit)
                .specialRequests(req.getSpecialRequests())
                .bookingReference("NQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .build();

        Booking saved = bookingRepository.save(booking);

        // Decrement available rooms
        hostel.setAvailableRooms(hostel.getAvailableRooms() - 1);
        hostelRepository.save(hostel);

        log.info("Booking created: {} for hostel: {}", saved.getBookingReference(), hostel.getName());
        return toResponse(saved);
    }

    public Page<BookingResponse> getUserBookings(Long userId, int page, int size) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable(page, size))
                .map(this::toResponse);
    }

    public Page<BookingResponse> getHostelBookings(Long hostelId, int page, int size) {
        return bookingRepository.findByHostelIdOrderByCreatedAtDesc(hostelId, pageable(page, size))
                .map(this::toResponse);
    }

    /** A booking can be looked up by its owner, or by OWNER/ADMIN staff. Others get a plain "not found". */
    public BookingResponse getBookingByReference(String reference, Long requesterId, boolean staff) {
        Booking booking = bookingRepository.findByBookingReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + reference));
        if (!staff && !booking.getUser().getId().equals(requesterId)) {
            throw new ResourceNotFoundException("Booking not found: " + reference);
        }
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse updateBookingStatus(Long bookingId, BookingStatusUpdateRequest req) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        Booking.BookingStatus prev = booking.getStatus();
        Booking.BookingStatus next = req.getStatus();

        if (!isAllowedTransition(prev, next)) {
            throw new BadRequestException("Cannot change a booking from " + prev + " to " + next + ".");
        }

        booking.setStatus(next);

        if (next == Booking.BookingStatus.CONFIRMED) {
            booking.setConfirmedAt(LocalDateTime.now());
        } else if (next == Booking.BookingStatus.CANCELLED || next == Booking.BookingStatus.REJECTED) {
            if (next == Booking.BookingStatus.CANCELLED) {
                booking.setCancelledAt(LocalDateTime.now());
            }
            booking.setCancellationReason(req.getReason());
            // PENDING/CONFIRMED bookings were holding a room: give it back (never above total capacity)
            releaseRoom(booking.getHostel().getId());
        }

        return toResponse(bookingRepository.save(booking));
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId, Long userId, String reason) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        if (!booking.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Not authorised to cancel this booking");
        }
        BookingStatusUpdateRequest req = new BookingStatusUpdateRequest(Booking.BookingStatus.CANCELLED, reason);
        return updateBookingStatus(bookingId, req);
    }

    /**
     * PENDING   -> CONFIRMED | CANCELLED | REJECTED
     * CONFIRMED -> COMPLETED | CANCELLED
     * everything else is final.
     */
    static boolean isAllowedTransition(Booking.BookingStatus from, Booking.BookingStatus to) {
        if (from == null || to == null) return false;
        return switch (from) {
            case PENDING -> to == Booking.BookingStatus.CONFIRMED
                    || to == Booking.BookingStatus.CANCELLED
                    || to == Booking.BookingStatus.REJECTED;
            case CONFIRMED -> to == Booking.BookingStatus.COMPLETED
                    || to == Booking.BookingStatus.CANCELLED;
            default -> false;
        };
    }

    private void releaseRoom(Long hostelId) {
        Hostel hostel = hostelRepository.findByIdForUpdate(hostelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hostel not found: " + hostelId));
        int current = hostel.getAvailableRooms() != null ? hostel.getAvailableRooms() : 0;
        int max = hostel.getTotalRooms() != null ? hostel.getTotalRooms() : Integer.MAX_VALUE;
        hostel.setAvailableRooms(Math.min(current + 1, max));
        hostelRepository.save(hostel);
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    // ---- Mapper ----
    private BookingResponse toResponse(Booking b) {
        return BookingResponse.builder()
                .id(b.getId())
                .bookingReference(b.getBookingReference())
                .hostelId(b.getHostel().getId())
                .hostelName(b.getHostel().getName())
                .hostelCity(b.getHostel().getCity())
                .roomType(b.getRoomType())
                .checkInDate(b.getCheckInDate())
                .checkOutDate(b.getCheckOutDate())
                .durationMonths(b.getDurationMonths())
                .status(b.getStatus())
                .totalAmount(b.getTotalAmount())
                .securityDepositPaid(b.getSecurityDepositPaid())
                .specialRequests(b.getSpecialRequests())
                .createdAt(b.getCreatedAt())
                .confirmedAt(b.getConfirmedAt())
                .build();
    }
}
