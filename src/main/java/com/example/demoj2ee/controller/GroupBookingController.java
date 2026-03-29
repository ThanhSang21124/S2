package com.example.demoj2ee.controller;

import com.example.demoj2ee.model.*;
import com.example.demoj2ee.repository.*;
import com.example.demoj2ee.service.GroupBookingService;
import com.example.demoj2ee.service.MomoService;
import com.example.demoj2ee.util.ThymeleafHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
public class GroupBookingController {

    @Autowired private GroupBookingService groupBookingService;
    @Autowired private ShowtimeRepository showtimeRepository;
    @Autowired private GroupBookingRepository groupBookingRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private GroupPaymentRepository groupPaymentRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private MomoService momoService;

    // ============================================================
    // TRANG CHINH - TAO / THAM GIA PHONG
    // ============================================================

    @GetMapping("/group")
    public String groupBookingPage(Model model) {
        model.addAttribute("showtimes", showtimeRepository.findAll());
        model.addAttribute("preselectedShowtimeId", null);
        return "group-booking";
    }

    /** Link từ trang chi tiết phim: /group-booking/{showtimeId} — chọn sẵn suất chiếu. */
    @GetMapping("/group-booking/{id}")
    public String groupBookingForShowtime(@PathVariable("id") Long showtimeId,
                                          Model model,
                                          RedirectAttributes ra) {
        if (!showtimeRepository.existsById(showtimeId)) {
            ra.addFlashAttribute("error", "Không tìm thấy suất chiếu.");
            return "redirect:/group";
        }
        model.addAttribute("showtimes", showtimeRepository.findAll());
        model.addAttribute("preselectedShowtimeId", showtimeId);
        return "group-booking";
    }

    // ============================================================
    // TAO PHONG NHOM MOI
    // ============================================================

    @PostMapping("/group/create")
    public String createGroup(@RequestParam Long showtimeId,
                              @RequestParam String creatorName,
                              @RequestParam(required = false) String creatorEmail,
                              @RequestParam(required = false) String creatorPhone,
                              HttpSession session,
                              RedirectAttributes ra) {
        try {
            User loggedInUser = (User) session.getAttribute("loggedInUser");
            if (loggedInUser != null) {
                creatorEmail = loggedInUser.getEmail();
                creatorPhone = loggedInUser.getPhone();
                if (creatorName == null || creatorName.isEmpty()) {
                    creatorName = loggedInUser.getFullName();
                }
            }
            if (creatorEmail == null || creatorEmail.isEmpty()) creatorEmail = "guest_" + System.currentTimeMillis() + "@pele.com";
            if (creatorPhone == null || creatorPhone.isEmpty()) creatorPhone = "0000000000";

            GroupBooking group = groupBookingService.createGroup(showtimeId, creatorName, creatorEmail, creatorPhone, loggedInUser);
            ra.addFlashAttribute("roomCode", group.getRoomCode());
            return "redirect:/group/" + group.getRoomCode();
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/group";
        }
    }

    // ============================================================
    // TRANG LOBBY - XEM PHONG VA MOI THANH VIEN
    // ============================================================

    @GetMapping("/group/{roomCode}")
    public String groupLobby(@PathVariable String roomCode, Model model, HttpSession session) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return "redirect:/group?error=Không+tìm+thấy+phòng";

        if (group.getStatus() == 3) return "redirect:/group?error=Phòng+đã+hết+hạn";
        if (group.getStatus() == 2) return "redirect:/group/" + roomCode + "/success";

        User loggedInUser = (User) session.getAttribute("loggedInUser");
        if (loggedInUser != null) {
            groupBookingService.ensureLoggedInMember(group.getId(), loggedInUser);
        }

        List<GroupMember> members = groupBookingService.getMembers(group.getId());

        // Tim thanh vien hien tai
        GroupMember currentMember = null;
        if (loggedInUser != null) {
            currentMember = members.stream()
                .filter(m -> m.getEmail().equals(loggedInUser.getEmail()))
                .findFirst().orElse(null);
        }
        if (currentMember == null) {
            for (GroupMember m : members) {
                if (m.isCreator()) {
                    currentMember = m;
                    break;
                }
            }
        }

        Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

        model.addAttribute("group", group);
        model.addAttribute("members", members);
        model.addAttribute("currentMember", currentMember);
        model.addAttribute("statusData", status);
        model.addAttribute("showtime", group.getShowtime());

        return "group-lobby";
    }

    // ============================================================
    // MOI THANH VIEN
    // ============================================================

    @PostMapping("/group/{roomCode}/invite")
    @ResponseBody
    public Map<String, Object> inviteMember(@PathVariable String roomCode,
                                            @RequestParam String name,
                                            @RequestParam String email,
                                            @RequestParam(required = false) String phone) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            GroupMember member = groupBookingService.addMember(group.getId(), name, email, phone);
            result.put("success", true);
            result.put("memberId", member.getId());
            result.put("name", member.getName());
            result.put("email", member.getEmail());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // THAM GIA PHONG - TIM THANH VIEN
    // ============================================================

    @GetMapping("/group/join")
    public String joinGroup(@RequestParam String roomCode,
                           @RequestParam(required = false) String email,
                           HttpSession session,
                           RedirectAttributes ra) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) {
            ra.addFlashAttribute("error", "Không tìm thấy phòng");
            return "redirect:/group";
        }
        if (group.getStatus() == 3) {
            ra.addFlashAttribute("error", "Phòng đã hết hạn");
            return "redirect:/group";
        }

        User loggedInUser = (User) session.getAttribute("loggedInUser");
        String effectiveEmail = (email != null && !email.isEmpty()) ? email : null;
        if ((effectiveEmail == null || effectiveEmail.isEmpty()) && loggedInUser != null) {
            effectiveEmail = loggedInUser.getEmail();
        }

        if (effectiveEmail != null && !effectiveEmail.isEmpty()) {
            Optional<GroupMember> member = groupMemberRepository.findByGroupBookingIdAndEmail(group.getId(), effectiveEmail);
            if (member.isPresent()) {
                if (member.get().getJoinStatus() == 0) {
                    member.get().setJoinStatus(1);
                    groupMemberRepository.save(member.get());
                }
                return "redirect:/group/" + roomCode + "?memberId=" + member.get().getId();
            }
            if (loggedInUser != null && effectiveEmail.equalsIgnoreCase(loggedInUser.getEmail())) {
                GroupMember newMember = groupBookingService.ensureLoggedInMember(group.getId(), loggedInUser);
                if (newMember != null) {
                    return "redirect:/group/" + roomCode + "?memberId=" + newMember.getId();
                }
            }
        }
        return "redirect:/group/" + roomCode;
    }

    // ============================================================
    // THAM GIA PHONG (TUY CHON - CHON GHE)
    // ============================================================

    @GetMapping("/group/{roomCode}/join")
    public String joinAsMember(@PathVariable String roomCode,
                               @RequestParam Long memberId,
                               RedirectAttributes ra) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return "redirect:/group?error=Không+tìm+thấy+phòng";

        GroupMember member = groupMemberRepository.findById(memberId).orElse(null);
        if (member != null && member.getJoinStatus() == 0) {
            member.setJoinStatus(1);
            groupMemberRepository.save(member);
        }
        return "redirect:/group/" + roomCode;
    }

    // ============================================================
    // TRANG CHON GHE (SEAT MAP)
    // ============================================================

    @GetMapping("/group/{roomCode}/seats")
    public String selectSeats(@PathVariable String roomCode,
                               @RequestParam(required = false) Long memberId,
                               Model model,
                               HttpSession session) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return "redirect:/group";

        if (group.getStatus() == 3) return "redirect:/group?error=Phòng+đã+hết+hạn";
        if (group.getStatus() == 2) return "redirect:/group/" + roomCode + "/success";

        Showtime showtime = group.getShowtime();
        User loggedInUser = (User) session.getAttribute("loggedInUser");

        // Tim member
        GroupMember currentMember = null;
        if (memberId != null) {
            currentMember = groupMemberRepository.findById(memberId).orElse(null);
        } else if (loggedInUser != null) {
            currentMember = groupMemberRepository.findByGroupBookingIdAndEmail(group.getId(), loggedInUser.getEmail()).orElse(null);
        }
        if (currentMember == null) {
            List<GroupMember> members = groupMemberRepository.findByGroupBookingId(group.getId());
            for (GroupMember m : members) {
                if (m.isCreator()) {
                    currentMember = m;
                    break;
                }
            }
        }

        // Lay danh sach ghe da ban
        Set<String> occupiedSeats = groupBookingService.getOccupiedSeats(showtime.getId(), roomCode);

        // Lay ghe da chon trong phong
        Set<String> groupSeats = new HashSet<>();
        List<GroupMember> allMembers = groupMemberRepository.findByGroupBookingId(group.getId());
        for (GroupMember m : allMembers) {
            if (m.getId() != null && currentMember != null && m.getId().equals(currentMember.getId())) continue;
            if (m.getSeats() != null && !m.getSeats().isEmpty()) {
                for (String s : m.getSeats().split(",")) {
                    groupSeats.add(s.trim());
                }
            }
        }

        Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

        model.addAttribute("group", group);
        model.addAttribute("showtime", showtime);
        model.addAttribute("rows", 10);
        model.addAttribute("cols", 10);
        model.addAttribute("products", Collections.emptyList());
        model.addAttribute("currentMember", currentMember);
        model.addAttribute("occupiedSeats", String.join(",", occupiedSeats));
        model.addAttribute("groupSeats", String.join(",", groupSeats));
        model.addAttribute("statusData", status);
        model.addAttribute("isGroupMode", true);

        return "group-seat";
    }

    @PostMapping("/group/{roomCode}/seats")
    @ResponseBody
    public Map<String, Object> saveSeats(@PathVariable String roomCode,
                                         @RequestParam Long memberId,
                                         @RequestParam String seats) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            groupBookingService.selectSeats(memberId, seats);

            Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());
            result.put("success", true);
            result.put("status", status);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // TRANG THANH TOAN
    // ============================================================

    @GetMapping("/group/{roomCode}/payment")
    public String groupPayment(@PathVariable String roomCode,
                               @RequestParam(required = false) Long memberId,
                               Model model,
                               HttpSession session) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return "redirect:/group";

        if (group.getStatus() == 3) return "redirect:/group?error=Phòng+đã+hết+hạn";
        if (group.getStatus() == 2) return "redirect:/group/" + roomCode + "/success";

        if (group.getAllSeats() == null || group.getAllSeats().isEmpty()) {
            return "redirect:/group/" + roomCode + "?error=Chưa+chọn+ghế";
        }

        // Setup payment neu chua co
        List<GroupPayment> existingPayments = groupPaymentRepository.findByGroupBookingId(group.getId());
        if (existingPayments.isEmpty()) {
            try {
                groupBookingService.setupSplitPayment(group.getId(), 0);
            } catch (Exception e) {
                return "redirect:/group/" + roomCode + "?error=" + e.getMessage();
            }
        }

        List<GroupMember> members = groupMemberRepository.findByGroupBookingId(group.getId());
        List<GroupPayment> payments = groupPaymentRepository.findByGroupBookingId(group.getId());
        Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

        // Tim currentMember
        User loggedInUser = (User) session.getAttribute("loggedInUser");
        GroupMember currentMember = null;
        boolean isHost = false;
        if (memberId != null) {
            currentMember = groupMemberRepository.findById(memberId).orElse(null);
        } else if (loggedInUser != null) {
            currentMember = groupMemberRepository.findByGroupBookingIdAndEmail(group.getId(), loggedInUser.getEmail()).orElse(null);
        }
        if (currentMember == null) {
            for (GroupMember m : members) {
                if (m.isCreator()) {
                    currentMember = m;
                    break;
                }
            }
        }
        if (currentMember != null) {
            isHost = currentMember.isCreator();
        }

        // Neu la host va chua chon mode thi hien thi tabs
        // Neu la host da chon single thi tu dong show QR
        // Neu la member (khong phai host) thi khong hien thi tabs
        boolean showModeSelection = isHost && group.getPaymentMode() == 0;

        // Tim payment cua currentMember (luon tim, bat chap paymentMode)
        GroupPayment currentPayment = null;
        if (currentMember != null && payments != null) {
            for (GroupPayment p : payments) {
                if (p.getMember() != null && p.getMember().getId().equals(currentMember.getId())) {
                    currentPayment = p;
                    break;
                }
            }
        }

        // Tinh toan truoc cac gia tri hien thi (tranh goi method trong Thymeleaf template)
        String fmtCurrentAmount = currentPayment != null
            ? formatCurrency(currentPayment.getAmount()) : "0đ";
        Long cpId = currentPayment != null ? currentPayment.getId() : 0L;
        Long cpAmount = currentPayment != null ? Math.round(currentPayment.getAmount()) : 0L;
        String cpName = currentPayment != null ? escapeJs(currentPayment.getMember().getName()) : "";
        String fmtFinalAmount = formatCurrency(group.getFinalAmount());

        // Pre-compute payment display data (tranh T(...) trong th:each)
        List<Map<String, Object>> paymentDisplayList = new ArrayList<>();
        for (GroupPayment p : payments) {
            Map<String, Object> pm = new HashMap<>();
            pm.put("id", p.getId());
            pm.put("amount", p.getAmount());
            pm.put("fmtAmount", formatCurrency(p.getAmount()));
            pm.put("memberName", p.getMember() != null ? p.getMember().getName() : "");
            pm.put("memberEscaped", p.getMember() != null ? escapeJs(p.getMember().getName()) : "");
            pm.put("roundedAmount", Math.round(p.getAmount()));
            pm.put("status", p.getStatus());
            pm.put("member", p.getMember());
            paymentDisplayList.add(pm);
        }

        model.addAttribute("group", group);
        model.addAttribute("members", members);
        model.addAttribute("payments", payments);
        model.addAttribute("paymentDisplayList", paymentDisplayList);
        model.addAttribute("statusData", status);
        model.addAttribute("showtime", group.getShowtime());
        model.addAttribute("currentMember", currentMember);
        model.addAttribute("isHost", isHost);
        model.addAttribute("showModeSelection", showModeSelection);
        model.addAttribute("currentPayment", currentPayment);

        // Cac gia tri da tinh toan san cho JS & hien thi
        model.addAttribute("currentPaymentId", cpId);
        model.addAttribute("currentPaymentAmount", cpAmount);
        model.addAttribute("currentMemberName", cpName);
        model.addAttribute("fmtCurrentAmount", fmtCurrentAmount);
        model.addAttribute("fmtFinalAmount", fmtFinalAmount);

        return "group-payment";
    }

    // ===== Helper method cho format currency =====
    private String formatCurrency(double amount) {
        java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(new java.util.Locale("vi", "VN"));
        return nf.format(amount) + "đ";
    }

    private String escapeJs(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "");
    }

    // ============================================================
    // THANH TOAN MOT NGUOI
    // ============================================================

    @PostMapping("/group/{roomCode}/pay-single")
    public String paySingle(@PathVariable String roomCode,
                            @RequestParam String customerName,
                            @RequestParam(required = false) String customerEmail,
                            @RequestParam(required = false) String customerPhone,
                            RedirectAttributes ra) {
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) return "redirect:/group";

            if (customerEmail == null || customerEmail.isEmpty()) customerEmail = "group@" + roomCode + ".pele";
            if (customerPhone == null || customerPhone.isEmpty()) customerPhone = "0000000000";

            Booking booking = groupBookingService.paySingle(group.getId(), customerName, customerEmail, customerPhone);
            ra.addFlashAttribute("bookingId", booking.getId());
            ra.addFlashAttribute("roomCode", roomCode);
            return "redirect:/group/" + roomCode + "/success";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/group/" + roomCode + "/payment";
        }
    }

    // ============================================================
    // CHON CHE DO THANH TOAN CHIA DEU
    // ============================================================

    @PostMapping("/group/{roomCode}/setup-split")
    public String setupSplitPayment(@PathVariable String roomCode,
                                    @RequestParam int paymentMode,
                                    RedirectAttributes ra) {
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) return "redirect:/group";

            groupBookingService.setupSplitPayment(group.getId(), paymentMode);
            return "redirect:/group/" + roomCode + "/payment";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/group/" + roomCode;
        }
    }

    // ============================================================
    // XAC NHAN THANH TOAN CHIA DEU (MO PHONG)
    // ============================================================

    @PostMapping("/group/{roomCode}/pay-split")
    @ResponseBody
    public Map<String, Object> paySplit(@PathVariable String roomCode,
                                        @RequestParam Long paymentId) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            GroupPayment payment = groupBookingService.confirmPayment(paymentId);
            Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

            result.put("success", true);
            result.put("payment", payment);
            result.put("status", status);

            Object st = status.get("status");
            if (st instanceof Number && ((Number) st).intValue() == 2) {
                result.put("allPaid", true);
            }
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // MOMO QR - Lay QR cho mot thanh vien
    // ============================================================
    @GetMapping("/group/{roomCode}/momo-qr")
    @ResponseBody
    public Map<String, Object> getMomoQr(@PathVariable String roomCode,
                                          @RequestParam Long paymentId) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            GroupPayment payment = groupPaymentRepository.findById(paymentId).orElse(null);
            if (payment == null) throw new RuntimeException("Payment not found");

            String qrContent = momoService.buildQrContent(paymentId);
            result.put("success", true);
            result.put("qrContent", qrContent);
            result.put("orderId", "GRP" + payment.getId() + System.currentTimeMillis());
            result.put("amount", Math.round(payment.getAmount()));
            result.put("memberName", payment.getMember().getName());
            result.put("paymentId", paymentId);
            result.put("mode", "split");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // MOMO QR - Lay QR cho thanh toan mot nguoi (toan bo)
    // ============================================================
    @GetMapping("/group/{roomCode}/momo-qr-single")
    @ResponseBody
    public Map<String, Object> getMomoQrSingle(@PathVariable String roomCode) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            double amount = group.getFinalAmount();
            String orderId = "GRP_SINGLE_" + System.currentTimeMillis();
            String requestId = UUID.randomUUID().toString();
            String qrContent = momoService.buildQrContentForSingle(
                amount, orderId, requestId,
                "Thanh toan ve nhom " + roomCode
            );

            result.put("success", true);
            result.put("qrContent", qrContent);
            result.put("orderId", orderId);
            result.put("amount", Math.round(amount));
            result.put("paymentId", "single");
            result.put("mode", "single");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // MOMO - Thanh toan mot nguoi (trai nghiem)
    // ============================================================
    @PostMapping("/group/{roomCode}/momo-pay-single")
    public String momoPaySingle(@PathVariable String roomCode,
                                 @RequestParam String customerName,
                                 @RequestParam(required = false) String customerEmail,
                                 @RequestParam(required = false) String customerPhone,
                                 RedirectAttributes ra) {
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) return "redirect:/group";

            if (customerEmail == null || customerEmail.isEmpty()) customerEmail = "group@" + roomCode + ".pele";
            if (customerPhone == null || customerPhone.isEmpty()) customerPhone = "0000000000";

            Booking booking = groupBookingService.paySingle(group.getId(), customerName, customerEmail, customerPhone);
            ra.addFlashAttribute("bookingId", booking.getId());
            ra.addFlashAttribute("roomCode", roomCode);
            return "redirect:/group/" + roomCode + "/success";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/group/" + roomCode + "/payment";
        }
    }

    // ============================================================
    // MOMO - Xac nhan thanh toan thu cong (sau khi quet QR)
    // ============================================================
    @PostMapping("/group/{roomCode}/momo-confirm")
    @ResponseBody
    public Map<String, Object> momoConfirm(@PathVariable String roomCode,
                                            @RequestParam Long paymentId) {
        Map<String, Object> result = new HashMap<>();
        try {
            GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
            if (group == null) throw new RuntimeException("Phòng không tồn tại");

            GroupPayment payment = momoService.confirmManual(paymentId);
            Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

            result.put("success", true);
            result.put("status", status);

            int confirmed = 0;
            List<GroupPayment> payments = groupPaymentRepository.findByGroupBookingId(group.getId());
            for (GroupPayment p : payments) {
                if ("PAID".equals(p.getStatus())) confirmed++;
            }
            result.put("allPaid", confirmed == payments.size() && !payments.isEmpty());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    // ============================================================
    // KIEM TRA TRANG THAI (AJAX POLLING)
    // ============================================================

    @GetMapping("/group/{roomCode}/status")
    @ResponseBody
    public Map<String, Object> getStatus(@PathVariable String roomCode) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return Map.of("error", "Not found");

        Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());
        List<GroupPayment> payments = groupPaymentRepository.findByGroupBookingId(group.getId());

        // Tra ve danh sach payments don gian cho JS
        List<Map<String, Object>> simplePayments = new ArrayList<>();
        for (GroupPayment p : payments) {
            Map<String, Object> pm = new HashMap<>();
            pm.put("id", p.getId());
            pm.put("status", p.getStatus());
            pm.put("amount", p.getAmount());
            pm.put("memberName", p.getMember() != null ? p.getMember().getName() : "");
            simplePayments.add(pm);
        }

        status.put("payments", simplePayments);
        int confirmed = 0;
        Object cc = status.get("confirmedCount");
        if (cc instanceof Number) {
            confirmed = ((Number) cc).intValue();
        }
        status.put("allPaid", confirmed == payments.size() && !payments.isEmpty());

        return status;
    }

    // ============================================================
    // TRANG THANH CONG
    // ============================================================

    @GetMapping("/group/{roomCode}/success")
    public String groupSuccess(@PathVariable String roomCode,
                               @RequestParam(required = false) Long bookingId,
                               Model model) {
        GroupBooking group = groupBookingService.getGroupByRoomCode(roomCode);
        if (group == null) return "redirect:/group";

        List<GroupMember> members = groupMemberRepository.findByGroupBookingId(group.getId());

        // Tim booking gan nhat
        Booking booking = null;
        if (bookingId != null) {
            booking = bookingRepository.findById(bookingId).orElse(null);
        } else {
            List<Booking> bookings = bookingRepository.findAll();
            for (int i = bookings.size() - 1; i >= 0; i--) {
                if (bookings.get(i).getCustomerEmail() != null &&
                    bookings.get(i).getCustomerEmail().contains(roomCode)) {
                    booking = bookings.get(i);
                    break;
                }
            }
        }

        Map<String, Object> status = groupBookingService.getGroupStatus(group.getId());

        model.addAttribute("group", group);
        model.addAttribute("members", members);
        model.addAttribute("booking", booking);
        model.addAttribute("statusData", status);
        model.addAttribute("showtime", group.getShowtime());

        return "group-success";
    }

    // ============================================================
    // VE NHOM CUA TOI
    // ============================================================

    @GetMapping("/my-group-bookings")
    public String myGroupBookings(HttpSession session, Model model) {
        User loggedInUser = (User) session.getAttribute("loggedInUser");
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        // Lọc: chỉ hiển thị phòng nhóm mà user là creator hoặc là thành viên
        List<GroupBooking> allGroups = groupBookingRepository.findAll();
        List<GroupBooking> myGroups = new java.util.ArrayList<>();
        for (GroupBooking g : allGroups) {
            if (g.getCreator() != null && g.getCreator().getId().equals(loggedInUser.getId())) {
                myGroups.add(g);
            } else {
                // Kiểm tra trong danh sách thành viên
                for (GroupMember m : groupMemberRepository.findByGroupBookingId(g.getId())) {
                    if (m.getEmail() != null && m.getEmail().equalsIgnoreCase(loggedInUser.getEmail())) {
                        myGroups.add(g);
                        break;
                    }
                }
            }
        }

        model.addAttribute("groupBookings", myGroups);
        return "my-group-bookings";
    }
}
