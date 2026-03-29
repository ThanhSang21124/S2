package com.example.demoj2ee.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "group_payments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class GroupPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double amount; // So tien can tra
    private String status; // PENDING/PAID/TIMEOUT

    @Column(columnDefinition = "TEXT")
    private String qrData; // Chuoi deep-link MoMo (co the rat dai)
    private String paymentMethod; // Phuong thuc thanh toan (MOMO, VNPAY_MOCK)
    private String momoOrderId; // Momo transaction ID
    private String momoRequestId; // Momo request ID
    private String momoTransId; // Momo transId after payment
    private String momoResponseCode; // Momo response code (0 = success)
    private LocalDateTime paidAt;

    @ManyToOne
    @JoinColumn(name = "group_booking_id")
    private GroupBooking groupBooking;

    @ManyToOne
    @JoinColumn(name = "member_id")
    private GroupMember member;
}
