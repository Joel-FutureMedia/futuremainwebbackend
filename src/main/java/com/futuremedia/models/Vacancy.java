package com.futuremedia.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity(name = "vacancies")
@Table(name = "vacancies")
public class Vacancy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    private LocalDate closingDate;

    /** Optional image or PDF path */
    private String mediaPath;

    /** IMAGE or PDF when media is present */
    private String mediaType;

    private boolean published = true;

    /** When set in the future, vacancy stays off the public site until this date. */
    private LocalDate scheduledPublishDate;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;

    @PrePersist
    protected void onCreate() {
        createdDate = LocalDateTime.now();
        updatedDate = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedDate = LocalDateTime.now();
    }

    @Transient
    public boolean isLive() {
        if (!published) {
            return false;
        }
        if (scheduledPublishDate == null) {
            return true;
        }
        return !scheduledPublishDate.isAfter(LocalDate.now());
    }
}
