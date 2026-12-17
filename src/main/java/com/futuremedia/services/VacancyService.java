package com.futuremedia.services;

import com.futuremedia.models.*;
import com.futuremedia.repositories.JobApplicationRepository;
import com.futuremedia.repositories.VacancyRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@Service
public class VacancyService {

    @Autowired
    private VacancyRepository vacancyRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private EntityManager entityManager;

    public Vacancy createVacancy(String title, String description, String closingDate,
                                 MultipartFile media, boolean published, String scheduledPublishDate,
                                 String notificationEmail, User currentUser) {
        if (title == null || title.isBlank()) {
            throw new BadRequestException("Title is required");
        }
        if (description == null || description.isBlank()) {
            throw new BadRequestException("Description is required");
        }

        Vacancy vacancy = new Vacancy();
        vacancy.setTitle(title.trim());
        vacancy.setDescription(description.trim());
        vacancy.setClosingDate(parseDate(closingDate, "closing date"));
        vacancy.setScheduledPublishDate(parseDate(scheduledPublishDate, "schedule date"));
        vacancy.setNotificationEmail(requireEmail(notificationEmail, "Redirect Email"));
        applyMedia(vacancy, media, false);
        vacancy.setPublished(published);
        vacancy.setCreatedBy(currentUser);
        return vacancyRepository.save(vacancy);
    }

    public Vacancy updateVacancy(Long id, String title, String description, String closingDate,
                                 MultipartFile media, Boolean published, String scheduledPublishDate,
                                 String notificationEmail) {
        Vacancy vacancy = getById(id);

        if (title != null && !title.isBlank()) {
            vacancy.setTitle(title.trim());
        }
        if (description != null && !description.isBlank()) {
            vacancy.setDescription(description.trim());
        }
        if (closingDate != null) {
            vacancy.setClosingDate(closingDate.isBlank() ? null : parseDate(closingDate, "closing date"));
        }
        if (scheduledPublishDate != null) {
            vacancy.setScheduledPublishDate(
                    scheduledPublishDate.isBlank() ? null : parseDate(scheduledPublishDate, "schedule date"));
        }
        if (notificationEmail != null) {
            vacancy.setNotificationEmail(requireEmail(notificationEmail, "Redirect Email"));
        }
        applyMedia(vacancy, media, true);
        if (published != null) {
            vacancy.setPublished(published);
        }

        return vacancyRepository.save(vacancy);
    }

    @Transactional
    public void deleteVacancy(Long id) {
        Vacancy vacancy = getById(id);
        // Existing databases created this column as required. Applications must remain after the post is removed.
        entityManager.createNativeQuery("ALTER TABLE job_applications ALTER COLUMN vacancy_id DROP NOT NULL")
                .executeUpdate();
        List<JobApplication> applications = jobApplicationRepository.findByVacancyOrderByAppliedDateDesc(vacancy);
        for (JobApplication application : applications) {
            if (application.getRoleTitle() == null || application.getRoleTitle().isBlank()) {
                application.setRoleTitle(vacancy.getTitle());
            }
            application.setVacancy(null);
        }
        jobApplicationRepository.saveAll(applications);
        jobApplicationRepository.flush();
        if (vacancy.getMediaPath() != null && !vacancy.getMediaPath().isBlank()) {
            fileStorageService.deleteFile(vacancy.getMediaPath());
        }
        vacancyRepository.delete(vacancy);
    }

    public Vacancy publishVacancy(Long id) {
        Vacancy vacancy = getById(id);
        if (vacancy.getNotificationEmail() == null || vacancy.getNotificationEmail().isBlank()) {
            throw new BadRequestException("Add the redirect email before publishing this vacancy");
        }
        vacancy.setPublished(true);
        vacancy.setScheduledPublishDate(null);
        return vacancyRepository.save(vacancy);
    }

    public Vacancy unpublishVacancy(Long id) {
        Vacancy vacancy = getById(id);
        vacancy.setPublished(false);
        return vacancyRepository.save(vacancy);
    }

    public Vacancy getById(Long id) {
        return vacancyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vacancy not found with id: " + id));
    }

    public List<Vacancy> getAllVacancies() {
        return vacancyRepository.findAllByOrderByCreatedDateDesc();
    }

    public List<Vacancy> getPublishedVacancies() {
        LocalDate today = LocalDate.now();
        return vacancyRepository.findByPublishedTrueOrderByCreatedDateDesc().stream()
                .filter(vacancy -> vacancy.getScheduledPublishDate() == null
                        || !vacancy.getScheduledPublishDate().isAfter(today))
                .toList();
    }

    private void applyMedia(Vacancy vacancy, MultipartFile media, boolean replacing) {
        if (media == null || media.isEmpty()) {
            if (!replacing) {
                vacancy.setMediaPath(null);
                vacancy.setMediaType(null);
            }
            return;
        }
        if (vacancy.getMediaPath() != null && !vacancy.getMediaPath().isBlank()) {
            fileStorageService.deleteFile(vacancy.getMediaPath());
        }
        vacancy.setMediaPath(fileStorageService.storeImageOrPdf(media, "vacancies"));
        vacancy.setMediaType(fileStorageService.detectMediaType(media));
    }

    private String requireEmail(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(label + " is required");
        }
        String email = value.trim();
        if (email.length() > 255 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new BadRequestException("Enter a valid " + label.toLowerCase());
        }
        return email;
    }

    private LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank() || "undefined".equalsIgnoreCase(value) || "null".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception ex) {
            throw new BadRequestException("Invalid " + label);
        }
    }
}
