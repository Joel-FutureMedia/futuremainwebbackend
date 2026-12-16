package com.futuremedia.services;

import com.futuremedia.models.*;
import com.futuremedia.repositories.NewsRepository;
import com.futuremedia.repositories.SubscriptionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class NewsService implements ApplicationRunner {

    @Autowired
    private NewsRepository newsRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Value("${server.port}")
    private String serverPort;

    @Value("${app.backend.url:}")
    private String backendUrl;

    /**
     * Admin posts go live immediately — no approval queue.
     * Promote any leftover pending stories on startup.
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<News> pending = newsRepository.findByApprovalStatusOrderByCreatedDateDesc(ApprovalStatus.PENDING);
        if (pending.isEmpty()) {
            return;
        }
        for (News news : pending) {
            news.setApprovalStatus(ApprovalStatus.APPROVED);
            if (news.getApprovedBy() == null) {
                news.setApprovedBy(news.getCreatedBy());
            }
            newsRepository.save(news);
        }
        System.out.println("Published " + pending.size() + " previously pending news stories.");
    }

    public News createNews(String title, String description, MultipartFile media, User currentUser) {
        validateContent(title, description);
        if (media == null || media.isEmpty()) {
            throw new BadRequestException("Image or video is required");
        }

        String mediaPath = fileStorageService.storeImageOrVideo(media, "news");
        String mediaType = fileStorageService.detectMediaType(media);

        News news = new News();
        news.setTitle(title.trim());
        news.setDescription(description.trim());
        news.setMediaPath(mediaPath);
        news.setMediaType(mediaType);
        news.setCreatedBy(currentUser);
        news.setApprovedBy(currentUser);
        news.setApprovalStatus(ApprovalStatus.APPROVED);

        News saved = newsRepository.save(news);
        sendNewsletterToSubscribers(saved);
        return saved;
    }

    public News updateNews(Long id, String title, String description, MultipartFile media, User currentUser) {
        News news = getById(id);

        boolean isOwner = news.getCreatedBy() != null && news.getCreatedBy().getId().equals(currentUser.getId());
        boolean isSuperAdmin = currentUser.getRole() == Role.SUPER_ADMIN;

        if (!isOwner && !isSuperAdmin) {
            throw new UnauthorizedException("You can only edit your own news");
        }

        if (title != null && !title.isBlank()) {
            news.setTitle(title.trim());
        }
        if (description != null && !description.isBlank()) {
            news.setDescription(description.trim());
        }
        if (media != null && !media.isEmpty()) {
            fileStorageService.deleteFile(news.getMediaPath());
            news.setMediaPath(fileStorageService.storeImageOrVideo(media, "news"));
            news.setMediaType(fileStorageService.detectMediaType(media));
        }

        news.setApprovalStatus(ApprovalStatus.APPROVED);
        if (news.getApprovedBy() == null) {
            news.setApprovedBy(currentUser);
        }

        return newsRepository.save(news);
    }

    public void deleteNews(Long id, User currentUser) {
        News news = getById(id);
        boolean isOwner = news.getCreatedBy() != null && news.getCreatedBy().getId().equals(currentUser.getId());
        boolean isSuperAdmin = currentUser.getRole() == Role.SUPER_ADMIN;

        if (!isOwner && !isSuperAdmin) {
            throw new UnauthorizedException("You can only delete your own news");
        }

        fileStorageService.deleteFile(news.getMediaPath());
        newsRepository.delete(news);
    }

    @Transactional
    public News approveNews(Long id, User actor) {
        News news = getById(id);
        news.setApprovalStatus(ApprovalStatus.APPROVED);
        news.setApprovedBy(actor);
        News saved = newsRepository.save(news);
        sendNewsletterToSubscribers(saved);
        return saved;
    }

    public News rejectNews(Long id, User actor) {
        // Approval workflow removed — keep endpoint for compatibility, publish instead of reject.
        return approveNews(id, actor);
    }

    public News getById(Long id) {
        return newsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("News not found with id: " + id));
    }

    public List<News> getAllNews() {
        return newsRepository.findAllByOrderByCreatedDateDesc();
    }

    public List<News> getApprovedNews() {
        return newsRepository.findByApprovalStatusOrderByCreatedDateDesc(ApprovalStatus.APPROVED);
    }

    public List<News> getPendingNews() {
        // No pending queue — return empty for legacy clients.
        return List.of();
    }

    public List<News> getMyNews(User user) {
        return newsRepository.findByCreatedByOrderByCreatedDateDesc(user);
    }

    private void sendNewsletterToSubscribers(News news) {
        List<Subscription> subscribers = subscriptionRepository.findByActiveTrue();
        String mediaUrl = buildMediaUrl(news.getMediaPath());

        // Detach newsletter payload so @Async work does not reuse the request DB session
        News payload = new News();
        payload.setId(news.getId());
        payload.setTitle(news.getTitle());
        payload.setDescription(news.getDescription());
        payload.setMediaPath(news.getMediaPath());
        payload.setMediaType(news.getMediaType());
        payload.setApprovalStatus(news.getApprovalStatus());
        payload.setCreatedDate(news.getCreatedDate());

        emailService.sendBulkNewsletter(subscribers, payload, mediaUrl);
    }

    private String buildMediaUrl(String mediaPath) {
        if (mediaPath == null) {
            return null;
        }
        if (mediaPath.startsWith("http")) {
            return mediaPath;
        }
        String base = backendUrl != null && !backendUrl.isBlank()
                ? backendUrl.replaceAll("/$", "")
                : "http://localhost:" + serverPort;
        return base + "/" + mediaPath.replace("\\", "/");
    }

    private void validateContent(String title, String description) {
        if (title == null || title.isBlank()) {
            throw new BadRequestException("Title is required");
        }
        if (description == null || description.isBlank()) {
            throw new BadRequestException("Description is required");
        }
    }
}
