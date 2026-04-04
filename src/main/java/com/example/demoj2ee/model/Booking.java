package com.example.demoj2ee.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne
    @JoinColumn(name = "showtime_id")
    private Showtime showtime;

    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String seatNumbers;
    private double totalAmount;
    private LocalDateTime bookingTime;

    @Column(length = 30)
    private String status = "PENDING";

    @Column(name = "allow_seat_change")
    private Boolean allowSeatChange = false;

    @Column(name = "allow_showtime_change")
    private Boolean allowShowtimeChange = false;

    @Column(name = "allow_movie_change")
    private Boolean allowMovieChange = false;

    @Column(name = "allow_cancel_booking")
    private Boolean allowCancelBooking = false;

    @Column(name = "dispute_note", columnDefinition = "LONGTEXT")
    private String disputeNote;

    @PrePersist
    public void prePersist() {
        if (bookingTime == null) {
            bookingTime = LocalDateTime.now();
        }
        normalizeStatus();
    }

    @PreUpdate
    public void preUpdate() {
        normalizeStatus();
    }

    private void normalizeStatus() {
        if (status == null || status.isBlank()) {
            status = "PENDING";
        } else {
            status = status.trim().toUpperCase();
        }
        if (allowSeatChange == null) {
            allowSeatChange = false;
        }
        if (allowShowtimeChange == null) {
            allowShowtimeChange = false;
        }
        if (allowMovieChange == null) {
            allowMovieChange = false;
        }
        if (allowCancelBooking == null) {
            allowCancelBooking = false;
        }
    }

    @Transient
    public boolean isSuccessStatus() {
        return "SUCCESS".equalsIgnoreCase(status);
    }

    @Transient
    public boolean isPendingStatus() {
        return "PENDING".equalsIgnoreCase(status);
    }

    @Transient
    public boolean isCancelledStatus() {
        return "CANCELLED".equalsIgnoreCase(status);
    }
}