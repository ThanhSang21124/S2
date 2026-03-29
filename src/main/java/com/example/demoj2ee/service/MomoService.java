package com.example.demoj2ee.service;

import com.example.demoj2ee.model.GroupPayment;
import com.example.demoj2ee.repository.GroupPaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class MomoService {

    @Autowired private GroupPaymentRepository groupPaymentRepository;

    // ===== MoMo API endpoints =====
    // Thay doi thanh URL production khi deploy
    private static final String MOMO_ENDPOINT = "https://test-payment.momo.vn/v2/gateway/api/create";
    private static final String MOMO_SECRET   = "K951B7266384EADDCB2B53F8C2C2C"; // Day la vi du - thay bang secret that
    private static final String MOMO_ACCESS_KEY = "F8BZXG838NK6H5HX";              // Day la vi du - thay bang access key that
    private static final String MOMO_PARTNER_CODE = "MOMOBKUN20180529";

    // ============================================================
    // Tao payload thanh toan MoMo cho mot GroupPayment
    // ============================================================
    @Transactional
    public String createPaymentUrl(Long paymentId, String returnUrl) {
        GroupPayment payment = groupPaymentRepository.findById(paymentId).orElse(null);
        if (payment == null) throw new RuntimeException("Payment not found: " + paymentId);

        String orderId  = "GRP" + payment.getId() + System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString();
        long amount = Math.round(payment.getAmount());

        String rawSignature = String.format(
            "accessKey=%s&amount=%d&extraData=&message=%s&orderId=%s&partnerCode=%s&requestId=%s&returnUrl=%s",
            MOMO_ACCESS_KEY, amount,
            URLEncoder.encode("Thanh toan ve nhom " + payment.getGroupBooking().getRoomCode(), StandardCharsets.UTF_8),
            orderId, MOMO_PARTNER_CODE, requestId, returnUrl
        );

        String signature = hmacSHA256(rawSignature, MOMO_SECRET);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("partnerCode",   MOMO_PARTNER_CODE);
        payload.put("partnerName",   "PELE Cinema");
        payload.put("storeId",      "PELE_CINEMA");
        payload.put("requestId",    requestId);
        payload.put("amount",       String.valueOf(amount));
        payload.put("orderId",      orderId);
        payload.put("orderInfo",    "Thanh toan ve nhom " + payment.getGroupBooking().getRoomCode());
        payload.put("redirectUrl",   returnUrl);
        payload.put("ipnUrl",       returnUrl);
        payload.put("lang",         "vi");
        payload.put("extraData",    "");
        payload.put("signature",    signature);

        payment.setMomoOrderId(orderId);
        payment.setMomoRequestId(requestId);
        payment.setQrData(buildDeepLink(payload));
        groupPaymentRepository.save(payment);

        return buildDeepLink(payload);
    }

    // ============================================================
    // Xu ly ket qua tu MoMo (callback / return URL)
    // ============================================================
    @Transactional
    public GroupPayment processCallback(Map<String, String> params) {
        String orderId    = params.get("orderId");
        String requestId  = params.get("requestId");
        String resultCode = params.get("resultCode"); // 0 = success
        String transId    = params.get("transId");

        GroupPayment payment = groupPaymentRepository.findAll().stream()
            .filter(p -> orderId != null && orderId.equals(p.getMomoOrderId()))
            .findFirst().orElse(null);

        if (payment == null) return null;

        payment.setMomoResponseCode(resultCode);
        payment.setMomoTransId(transId);

        if ("0".equals(resultCode)) {
            payment.setStatus("PAID");
            payment.setPaidAt(LocalDateTime.now());
        } else {
            payment.setStatus("FAILED");
        }

        groupPaymentRepository.save(payment);
        return payment;
    }

    // ============================================================
    // Lay QR content (du lieu hien thi trong modal)
    // Su dung qrData nhu moti QR content thay vi URL MoMo
    // ============================================================
    public String buildQrContent(Long paymentId) {
        GroupPayment payment = groupPaymentRepository.findById(paymentId).orElse(null);
        if (payment == null) return "";

        String orderId = "GRP" + payment.getId() + System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString();
        long amount = Math.round(payment.getAmount());

        payment.setMomoOrderId(orderId);
        payment.setMomoRequestId(requestId);
        groupPaymentRepository.save(payment);

        return buildMomoPayLoad(payment.getMember().getEmail(), amount, orderId, requestId,
            "Thanh toan ve nhom " + payment.getGroupBooking().getRoomCode());
    }

    // ============================================================
    // Lay QR content cho thanh toan mot nguoi (toan bo)
    // ============================================================
    public String buildQrContentForSingle(double amount, String orderId, String requestId, String orderInfo) {
        return buildMomoPayLoad("", Math.round(amount), orderId, requestId, orderInfo);
    }

    /**
     * Xac nhan thanh toan thu cong (khi nguoi bam "Da thanh toan" sau khi quet QR).
     * Dung cho che do mock hoac khi MoMo callback khong hoat dong.
     */
    @Transactional
    public GroupPayment confirmManual(Long paymentId) {
        GroupPayment payment = groupPaymentRepository.findById(paymentId).orElse(null);
        if (payment == null) throw new RuntimeException("Payment not found");

        payment.setStatus("PAID");
        payment.setMomoResponseCode("0");
        payment.setPaidAt(LocalDateTime.now());
        groupPaymentRepository.save(payment);
        return payment;
    }

    // ============================================================
    // BUILD MoMo deep-link / QR content
    // ============================================================
    private String buildMomoPayLoad(String email, long amount, String orderId,
                                     String requestId, String orderInfo) {
        String raw = String.format(
            "accessKey=%s&amount=%d&extraData=&message=%s&orderId=%s&partnerCode=%s&requestId=%s&returnUrl=",
            MOMO_ACCESS_KEY, amount,
            URLEncoder.encode(orderInfo, StandardCharsets.UTF_8),
            orderId, MOMO_PARTNER_CODE, requestId
        );
        String signature = hmacSHA256(raw, MOMO_SECRET);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("partnerCode", MOMO_PARTNER_CODE);
        payload.put("partnerName", "PELE Cinema");
        payload.put("storeId", "PELE_CINEMA");
        payload.put("requestId", requestId);
        payload.put("amount", String.valueOf(amount));
        payload.put("orderId", orderId);
        payload.put("orderInfo", orderInfo);
        payload.put("redirectUrl", "");
        payload.put("ipnUrl", "");
        payload.put("lang", "vi");
        payload.put("extraData", "");
        payload.put("signature", signature);

        return buildDeepLink(payload);
    }

    private String buildDeepLink(Map<String, Object> payload) {
        StringBuilder dl = new StringBuilder("momo://app?action=pay");
        for (Map.Entry<String, Object> e : payload.entrySet()) {
            if (e.getValue() != null && !e.getValue().toString().isEmpty()) {
                dl.append("&").append(e.getKey())
                  .append("=").append(URLEncoder.encode(e.getValue().toString(), StandardCharsets.UTF_8));
            }
        }
        return dl.toString();
    }

    // ============================================================
    // HMAC-SHA256
    // ============================================================
    private String hmacSHA256(String data, String key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            throw new RuntimeException("HMAC-SHA256 error", e);
        }
    }
}
