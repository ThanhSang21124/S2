package com.example.demoj2ee.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "movies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Movie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "LONGTEXT")
    private String description;

    private String director;

    private String cast;

    private Integer duration;

    private LocalDate releaseDate;

    @Column(columnDefinition = "TEXT")
    private String posterUrl;

    private String genre;

    private String trailerUrl;

    private String ageRating;

    @Column(columnDefinition = "TEXT")
    private String detailUrl;

    private String bookingCode;

    @PrePersist
    @PreUpdate
    public void normalizeData() {
        if (title != null) title = title.trim();
        if (genre != null) genre = genre.trim();
        if (director != null) director = director.trim();
    }

    @Transient
    public String getDurationText() {
        return duration != null ? duration + " phút" : "Chưa cập nhật";
    }
}