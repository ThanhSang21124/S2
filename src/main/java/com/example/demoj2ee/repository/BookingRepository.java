package com.example.demoj2ee.repository;

import com.example.demoj2ee.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByShowtimeId(Long showtimeId);

    List<Booking> findByCustomerEmailIgnoreCaseOrderByBookingTimeDesc(String customerEmail);

    List<Booking> findByUserId(Long userId);

    Optional<Booking> findByUserIdAndShowtimeId(Long userId, Long showtimeId);

    @Query("SELECT DISTINCT b FROM Booking b " +
            "LEFT JOIN FETCH b.showtime s " +
            "LEFT JOIN FETCH s.movie " +
            "LEFT JOIN FETCH s.room " +
            "WHERE b.user.id = :userId " +
            "ORDER BY b.bookingTime DESC")
    List<Booking> findByUserIdWithDetails(@Param("userId") Long userId);

    long countByStatusIgnoreCase(String status);

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b")
    Double sumTotalRevenue();

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b " +
            "WHERE b.bookingTime >= :startTime AND b.bookingTime < :endTime")
    Double sumRevenueBetween(@Param("startTime") LocalDateTime startTime,
                             @Param("endTime") LocalDateTime endTime);

    @Query("SELECT DISTINCT b FROM Booking b " +
            "LEFT JOIN FETCH b.showtime s " +
            "LEFT JOIN FETCH s.movie " +
            "LEFT JOIN FETCH s.room " +
            "ORDER BY b.bookingTime DESC")
    List<Booking> findAllWithDetailsOrderByBookingTimeDesc();

    @Query("SELECT m.title, COUNT(b.id) " +
            "FROM Booking b " +
            "JOIN b.showtime s " +
            "JOIN s.movie m " +
            "GROUP BY m.id, m.title " +
            "ORDER BY COUNT(b.id) DESC")
    List<Object[]> findTopBookedMovies();
}