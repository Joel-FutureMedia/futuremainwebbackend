package com.futuremedia.models;

import com.fasterxml.jackson.annotation.JsonView;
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

    /**
     * Hiring inbox for this role. Applications are emailed here and to the
     * vacancies team address. Hidden on the public site.
     */
    @JsonView(AdminView.class)
    @Column(length = 255)
    private String notificationEmail;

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

    /** Public vacancy responses. */
    public static class PublicView {
    }

    /** Admin vacancy responses, including the hiring inbox. */
    public static class AdminView {
    }

    @JsonView(AdminView.class)
    public String getNotificationEmail() {
        return notificationEmail;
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
