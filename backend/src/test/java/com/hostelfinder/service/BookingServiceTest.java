package com.hostelfinder.service;

import com.hostelfinder.dto.BookingDTOs.BookingCreateRequest;
import com.hostelfinder.dto.BookingDTOs.BookingStatusUpdateRequest;
import com.hostelfinder.exception.BadRequestException;
import com.hostelfinder.model.Booking;
import com.hostelfinder.model.Hostel;
import com.hostelfinder.model.User;
import com.hostelfinder.repository.BookingRepository;
import com.hostelfinder.repository.HostelRepository;
import com.hostelfinder.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private HostelRepository hostelRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private BookingService bookingService;

    private Hostel hostel;
    private User student;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        hostel = Hostel.builder()
                .id(10L).name("Test PG").city("Bengaluru")
                .pricePerMonth(new BigDecimal("10000"))
                .totalRooms(5).availableRooms(3).isActive(true)
                .build();
        student = User.builder().id(7L).fullName("Student").email("s@example.com").build();

        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(hostelRepository.save(any(Hostel.class))).thenAnswer(inv -> inv.getArgument(0));
        when(hostelRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(hostel));
    }

    private Booking bookingWithStatus(Booking.BookingStatus status) {
        Booking b = Booking.builder().id(1L).user(student).hostel(hostel).status(status)
                .bookingReference("NQ-TEST").build();
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(b));
        return b;
    }

    @Test
    void cancellingTwice_isRejected_andDoesNotInflateRooms() {
        bookingWithStatus(Booking.BookingStatus.CANCELLED);

        assertThatThrownBy(() -> bookingService.updateBookingStatus(1L,
                new BookingStatusUpdateRequest(Booking.BookingStatus.CANCELLED, "again")))
                .isInstanceOf(BadRequestException.class);

        assertThat(hostel.getAvailableRooms()).isEqualTo(3);
        verify(hostelRepository, never()).save(any(Hostel.class));
    }

    @Test
    void cancellingPendingBooking_releasesOneRoom() {
        bookingWithStatus(Booking.BookingStatus.PENDING);

        bookingService.updateBookingStatus(1L,
                new BookingStatusUpdateRequest(Booking.BookingStatus.CANCELLED, "changed plans"));

        assertThat(hostel.getAvailableRooms()).isEqualTo(4);
    }

    @Test
    void rejectingPendingBooking_releasesRoom_butNeverAboveCapacity() {
        hostel.setAvailableRooms(5); // already at total capacity
        bookingWithStatus(Booking.BookingStatus.PENDING);

        bookingService.updateBookingStatus(1L,
                new BookingStatusUpdateRequest(Booking.BookingStatus.REJECTED, "full"));

        assertThat(hostel.getAvailableRooms()).isEqualTo(5);
    }

    @Test
    void completedBooking_cannotBeCancelled() {
        bookingWithStatus(Booking.BookingStatus.COMPLETED);

        assertThatThrownBy(() -> bookingService.updateBookingStatus(1L,
                new BookingStatusUpdateRequest(Booking.BookingStatus.CANCELLED, null)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void createBooking_withNoRoomsLeft_isRejected() {
        hostel.setAvailableRooms(0);
        when(userRepository.findById(7L)).thenReturn(Optional.of(student));

        BookingCreateRequest req = new BookingCreateRequest();
        req.setHostelId(10L);
        req.setCheckInDate(LocalDate.now().plusDays(3));

        assertThatThrownBy(() -> bookingService.createBooking(req, 7L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("No rooms");
    }

    @Test
    void createBooking_takesOneRoom() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(student));

        BookingCreateRequest req = new BookingCreateRequest();
        req.setHostelId(10L);
        req.setCheckInDate(LocalDate.now().plusDays(3));
        req.setDurationMonths(2);

        var response = bookingService.createBooking(req, 7L);

        assertThat(hostel.getAvailableRooms()).isEqualTo(2);
        assertThat(response.getTotalAmount()).isEqualByComparingTo("20000");
    }
}
