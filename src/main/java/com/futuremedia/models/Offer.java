package com.futuremedia.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
@Table(name = "offers")
public class Offer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String slug;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id")
    private OfferCategory category;

    private String brandKey;

    @Column(nullable = false)
    private String brandName;

    private String brandLogoUrl;

    @Column(nullable = false)
    private String title;

    @Column(length = 500)
    private String subtitle;

    @Column(length = 4000)
    private String description;

    private String imageUrl;

    private String fit = "cover";

    private String whenText;

    private String withHost;

    @Column(length = 4000)
    private String benefits;

    @Column(length = 2000)
    private String prime;

    private boolean published = true;

    private int sortOrder;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
