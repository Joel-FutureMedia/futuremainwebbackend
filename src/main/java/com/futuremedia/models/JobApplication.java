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
@Entity(name = "job_applications")
@Table(name = "job_applications")
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Cleared when the vacancy is deleted. The application itself stays until it is deleted by hand. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "vacancy_id")
    private Vacancy vacancy;

    /** Role name kept after the vacancy post is removed. */
    @Column(length = 255)
    private String roleTitle;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String surname;

    /** Nullable so applications saved before this field existed still load. New applications require it. */
    @Column(length = 255)
    private String email;

    /** Nullable so applications saved before this field existed still load. New applications require it. */
    @Column(length = 50)
    private String telephone;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private String highestQualification;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String workExperience;

    @Column(nullable = false)
    private boolean namibian;

    /** CV document URL in MinIO — PDF/DOC/DOCX/CSV only, never stored in PostgreSQL */
    @Column(nullable = false)
    private String cvPath;

    @Column(nullable = false, updatable = false)
    private LocalDateTime appliedDate;

    @PrePersist
    protected void onCreate() {
        appliedDate = LocalDateTime.now();
    }
}
