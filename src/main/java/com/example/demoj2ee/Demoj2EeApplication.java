package com.example.demoj2ee;

import com.example.demoj2ee.model.*;
import com.example.demoj2ee.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@SpringBootApplication(scanBasePackages = "com.example.demoj2ee")
@EnableScheduling
public class Demoj2EeApplication {

    public static void main(String[] args) {
        SpringApplication.run(Demoj2EeApplication.class, args);
    }

    private String resolveGenre(String title) {
        if (title == null) return "Hành Động";

        return switch (title.trim().toUpperCase()) {
            case "THOÁT KHỎI TẬN THẾ" -> "Viễn Tưởng";
            case "HẸN EM NGÀY NHẬT THỰC" -> "Tình Cảm";
            case "QUỶ NHẬP TRÀNG 2", "QUỶ NHẬP TRÀNG 2" -> "Kinh Dị";
            case "ĐẾM NGÀY XA MẸ" -> "Tình Cảm";
            case "VÙNG ĐẤT LUÂN HỒI", "VÙNG ĐẤT LUÂN HỒI" -> "Viễn Tưởng";
            case "KUNG FU QUẢI CHƯỞNG" -> "Hành Động";
            case "CHÚNG SẼ ĐOẠT MẠNG", "CHÚNG SẼ ĐOẠT MẠNG" -> "Kinh Dị";
            case "TỨ HỔ ĐẠI NÁO" -> "Hài Hước";
            case "PROJECT Y: GÁI NGOAN ĐỔI ĐỜI" -> "Hài Hước";
            case "CÔ BÉ CORALINE" -> "Hoạt Hình";
            case "LA TIỂU HẮC CHIẾN KÝ 2" -> "Hoạt Hình";
            case "CÁ VOI NHỎ CHU DU ĐẠI DƯƠNG" -> "Hoạt Hình";
            case "THỎ ƠI!!" -> "Hoạt Hình";
            case "TIẾNG THÉT 7" -> "Kinh Dị";
            case "MẶT NẠ DA NGƯỜI" -> "Kinh Dị";
            case "OMUKADE: CON RẾT NGƯỜI" -> "Kinh Dị";
            case "TRỢ LÝ NHÀ XÁC" -> "Kinh Dị";
            case "CÔ DÂU!" -> "Kinh Dị";
            case "GREENLAND 2: ĐẠI DI CƯ" -> "Hành Động";
            case "QUỐC BẢO" -> "Hành Động";
            default -> "Hành Động";
        };
    }

    @Bean
    @Order(1)
    public CommandLineRunner initAdmin(UserRepository userRepository) {
        return args -> {
            User admin = userRepository.findByUsername("admin");
            if (admin == null) {
                admin = new User();
                admin.setUsername("admin");
                admin.setEmail("admin@pele.com");
                admin.setFullName("Quan Tri Vien");
                admin.setRole("ADMIN");
                System.out.println("=== Admin account created: admin / admin123 ===");
            }
            admin.setPassword("admin123");
            admin.setRole("ADMIN");
            userRepository.save(admin);
            System.out.println("=== Admin password & role ensured: admin / admin123 ===");
        };
    }

    @Bean
    @Order(2)
    public CommandLineRunner initRooms(RoomRepository roomRepository) {
        return args -> {
            if (roomRepository.count() > 0) return;

            Room r1 = new Room(null, "Rạp 1 - Standard", 10, 12);
            Room r2 = new Room(null, "Rạp 2 - Standard", 10, 12);
            Room r3 = new Room(null, "Rạp 3 - VIP", 8, 10);
            Room r4 = new Room(null, "Rạp 4 - IMAX", 12, 14);
            Room r5 = new Room(null, "Rạp 5 - 4DX", 8, 8);

            roomRepository.save(r1);
            roomRepository.save(r2);
            roomRepository.save(r3);
            roomRepository.save(r4);
            roomRepository.save(r5);

            System.out.println("=== Seeded 5 cinema rooms ===");
        };
    }

    @Bean
    @Order(3)
    public CommandLineRunner initMovies(MovieRepository movieRepository) {
        return args -> {
            if (movieRepository.count() > 0) return;

            ObjectMapper mapper = new ObjectMapper();

            try (InputStream is = new ClassPathResource("seed/movies_current_showing_seed_full_27.json").getInputStream()) {
                List<Map<String, String>> rows = mapper.readValue(is, new TypeReference<>() {});

                for (Map<String, String> row : rows) {
                    Movie m = new Movie();
                    m.setTitle(row.get("title"));
                    m.setAgeRating(row.get("ageRating"));
                    m.setPosterUrl(row.get("posterUrl"));
                    m.setDetailUrl(row.get("detailUrl"));
                    m.setTrailerUrl(row.get("trailerUrl"));
                    m.setBookingCode(row.get("bookingCode"));

                    m.setDescription("Đang cập nhật nội dung phim.");
                    m.setDirector("Đang cập nhật");
                    m.setCast("Đang cập nhật");
                    m.setDuration(null);
                    m.setReleaseDate(null);
                    m.setGenre(resolveGenre(row.get("title")));

                    movieRepository.save(m);
                }

                System.out.println("=== Seeded " + rows.size() + " current movies from JSON ===");
            } catch (Exception e) {
                System.out.println("=== ERROR seeding movies from JSON ===");
                e.printStackTrace();
            }
        };
    }

    @Bean
    @Order(4)
    public CommandLineRunner initShowtimes(
            MovieRepository movieRepository,
            RoomRepository roomRepository,
            ShowtimeRepository showtimeRepository) {
        return args -> {
            if (showtimeRepository.count() > 0) return;

            var movies = movieRepository.findAll();
            var rooms = roomRepository.findAll();

            if (movies.isEmpty() || rooms.isEmpty()) {
                System.out.println("=== Skipping showtimes: movies or rooms empty ===");
                return;
            }

            LocalDateTime now = LocalDateTime.now();

            Showtime s1 = new Showtime();
            s1.setMovie(movies.get(0));
            s1.setRoom(rooms.get(3));
            s1.setStartTime(now.plusDays(1).withHour(14).withMinute(0));
            s1.setPrice(120000);
            showtimeRepository.save(s1);

            Showtime s2 = new Showtime();
            s2.setMovie(movies.get(1));
            s2.setRoom(rooms.get(0));
            s2.setStartTime(now.plusDays(1).withHour(9).withMinute(0));
            s2.setPrice(70000);
            showtimeRepository.save(s2);

            Showtime s3 = new Showtime();
            s3.setMovie(movies.get(4));
            s3.setRoom(rooms.get(2));
            s3.setStartTime(now.plusDays(2).withHour(19).withMinute(30));
            s3.setPrice(150000);
            showtimeRepository.save(s3);

            Showtime s4 = new Showtime();
            s4.setMovie(movies.get(7));
            s4.setRoom(rooms.get(1));
            s4.setStartTime(now.plusDays(2).withHour(17).withMinute(0));
            s4.setPrice(90000);
            showtimeRepository.save(s4);

            Showtime s5 = new Showtime();
            s5.setMovie(movies.get(8));
            s5.setRoom(rooms.get(4));
            s5.setStartTime(now.plusDays(3).withHour(21).withMinute(0));
            s5.setPrice(180000);
            showtimeRepository.save(s5);

            System.out.println("=== Seeded 5 showtimes (current movies) ===");
        };
    }

    @Bean
    @Order(5)
    public CommandLineRunner initTicketPasses(UserRepository userRepository,
                                              BookingRepository bookingRepository,
                                              TicketPassRepository ticketPassRepository) {
        return args -> {
            if (ticketPassRepository.count() > 0) return;

            var users = userRepository.findAll();
            if (users.isEmpty()) {
                System.out.println("=== Skipping ticket passes: no users ===");
                return;
            }

            User seller = users.get(0);

            TicketPass p1 = new TicketPass();
            p1.setSeller(seller);
            p1.setPassPrice(85000);
            p1.setReason("Mình có vé thừa phim THOÁT KHỎI TẬN THẾ, ai cần liên hệ nha.");
            p1.setContactInfo("Zalo: 0912345678");
            p1.setStatus("AVAILABLE");
            ticketPassRepository.save(p1);

            TicketPass p2 = new TicketPass();
            p2.setSeller(seller);
            p2.setPassPrice(70000);
            p2.setReason("Vé HẸN EM NGÀY NHẬT THỰC không đi được, bán lại giá mềm.");
            p2.setContactInfo("Facebook: PeleCinema");
            p2.setStatus("AVAILABLE");
            ticketPassRepository.save(p2);

            TicketPass p3 = new TicketPass();
            p3.setSeller(seller);
            p3.setPassPrice(120000);
            p3.setReason("Vé VIP phim VÙNG ĐẤT LUÂN HỒI, ghế đẹp giữa rạp.");
            p3.setContactInfo("Zalo: 0912345678");
            p3.setStatus("AVAILABLE");
            ticketPassRepository.save(p3);

            TicketPass p4 = new TicketPass();
            p4.setSeller(seller);
            p4.setPassPrice(90000);
            p4.setReason("Bán gấp vé TỨ HỔ ĐẠI NÁO, vé Standard.");
            p4.setContactInfo("Instagram: @pelecinema");
            p4.setStatus("AVAILABLE");
            ticketPassRepository.save(p4);

            TicketPass p5 = new TicketPass();
            p5.setSeller(seller);
            p5.setPassPrice(180000);
            p5.setReason("Vé 4DX PROJECT Y, trải nghiệm cực đã, thừa 1 vé.");
            p5.setContactInfo("Zalo: 0912345678");
            p5.setStatus("AVAILABLE");
            ticketPassRepository.save(p5);

            System.out.println("=== Seeded 5 ticket passes ===");
        };
    }

    @Bean
    @Order(6)
    public CommandLineRunner initDatingProfiles(UserRepository userRepository,
                                                DatingProfileRepository datingProfileRepository) {
        return args -> {
            if (datingProfileRepository.count() > 0) return;

            var users = userRepository.findAll();
            if (users.isEmpty()) return;

            if (users.size() >= 1) {
                User admin = users.get(0);
                DatingProfile dp = new DatingProfile(admin);
                dp.setDisplayName("Admin Pele");
                dp.setAge(25);
                dp.setHeight(175.0);
                dp.setHometown("TP. Hồ Chí Minh");
                dp.setMaritalStatus("SINGLE");
                dp.setBio("Chào mọi người! Mình là fan phim kinh điển. Rất vui được kết bạn!");
                dp.setAvatarUrl("https://ui-avatars.com/api/?name=Admin+Pele&background=E50914&color=fff&size=256");
                dp.setActive(true);
                datingProfileRepository.save(dp);
                System.out.println("=== Seeded demo dating profile for admin ===");
            }
        };
    }
}