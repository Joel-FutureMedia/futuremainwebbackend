package com.futuremedia.services;

import com.futuremedia.models.BadRequestException;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Stores all files (images, videos, CVs, CSVs, documents) in MinIO S3.
 * PostgreSQL only keeps the public URL / object key — never file bytes.
 */
@Service
public class FileStorageService {

    private static final List<String> IMAGE_EXTENSIONS = Arrays.asList("jpg", "jpeg", "png", "webp");
    private static final List<String> VIDEO_EXTENSIONS = Arrays.asList("mp4", "mov", "avi");
    private static final List<String> DOCUMENT_EXTENSIONS = Arrays.asList("pdf", "doc", "docx", "csv");
    private static final List<String> IMAGE_MIME = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );
    private static final List<String> VIDEO_MIME = Arrays.asList(
            "video/mp4", "video/quicktime", "video/x-msvideo", "video/avi"
    );
    private static final List<String> DOCUMENT_MIME = Arrays.asList(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/csv",
            "application/csv",
            "application/vnd.ms-excel"
    );

    @Autowired
    private MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    @Value("${minio.public-url}")
    private String publicUrl;

    public String storeImageOrVideo(MultipartFile file, String subFolder) {
        validateNotEmpty(file);
        String ext = getExtension(file.getOriginalFilename());
        String contentType = mime(file);

        boolean isImage = IMAGE_EXTENSIONS.contains(ext) || IMAGE_MIME.contains(contentType);
        boolean isVideo = VIDEO_EXTENSIONS.contains(ext) || VIDEO_MIME.contains(contentType);

        if (!isImage && !isVideo) {
            throw new BadRequestException(
                    "Invalid file type. Only images (jpg, jpeg, png, webp) or videos (mp4, mov, avi) are allowed.");
        }

        return store(file, subFolder);
    }

    public String storeImageOnly(MultipartFile file, String subFolder) {
        validateNotEmpty(file);
        String ext = getExtension(file.getOriginalFilename());
        String contentType = mime(file);

        if (!IMAGE_EXTENSIONS.contains(ext) && !IMAGE_MIME.contains(contentType)) {
            throw new BadRequestException(
                    "Invalid file type. Only images (jpg, jpeg, png, webp) are allowed.");
        }

        return store(file, subFolder);
    }

    /**
     * Store an offer/cover image cropped and fitted to 1920×1080 (16:9).
     * Center-crops to 16:9 then scales to exact cover size so every upload fills the widget cleanly.
     */
    public String storeCoverImage1920(MultipartFile file, String subFolder) {
        validateNotEmpty(file);
        String ext = getExtension(file.getOriginalFilename());
        String contentType = mime(file);
        if (!IMAGE_EXTENSIONS.contains(ext) && !IMAGE_MIME.contains(contentType)) {
            throw new BadRequestException(
                    "Invalid file type. Only images (jpg, jpeg, png, webp) are allowed.");
        }

        try {
            BufferedImage source = ImageIO.read(file.getInputStream());
            if (source == null) {
                // Decoder unavailable (e.g. some webp builds) — store original so upload still succeeds.
                return store(file, subFolder);
            }

            final int targetW = 1920;
            final int targetH = 1080;
            double targetRatio = (double) targetW / targetH;
            int srcW = source.getWidth();
            int srcH = source.getHeight();
            if (srcW <= 0 || srcH <= 0) {
                throw new BadRequestException("Could not read image dimensions");
            }

            double srcRatio = (double) srcW / srcH;
            int cropW = srcW;
            int cropH = srcH;
            int cropX = 0;
            int cropY = 0;
            if (srcRatio > targetRatio) {
                // Too wide — crop sides
                cropW = (int) Math.round(srcH * targetRatio);
                cropX = (srcW - cropW) / 2;
            } else if (srcRatio < targetRatio) {
                // Too tall — crop top/bottom
                cropH = (int) Math.round(srcW / targetRatio);
                cropY = (srcH - cropH) / 2;
            }

            BufferedImage cropped = source.getSubimage(
                    Math.max(0, cropX),
                    Math.max(0, cropY),
                    Math.min(cropW, srcW),
                    Math.min(cropH, srcH)
            );

            BufferedImage cover = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = cover.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.drawImage(cropped, 0, 0, targetW, targetH, null);
            } finally {
                g.dispose();
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            String outExt = "jpg";
            String outMime = "image/jpeg";
            if ("png".equals(ext) || "image/png".equals(contentType)) {
                outExt = "png";
                outMime = "image/png";
                ImageIO.write(cover, "png", out);
            } else {
                ImageIO.write(cover, "jpg", out);
            }
            byte[] bytes = out.toByteArray();
            if (bytes.length == 0) {
                throw new BadRequestException("Failed to encode cover image");
            }

            String objectKey = trimSlash(subFolder) + "/" + UUID.randomUUID() + "." + outExt;
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                    .contentType(outMime)
                    .build());
            return toPublicUrl(objectKey);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Failed to process cover image: " + e.getMessage());
        }
    }

    public String storeImageOrPdf(MultipartFile file, String subFolder) {
        validateNotEmpty(file);
        String ext = getExtension(file.getOriginalFilename());
        String contentType = mime(file);

        boolean isImage = IMAGE_EXTENSIONS.contains(ext) || IMAGE_MIME.contains(contentType);
        boolean isPdf = "pdf".equals(ext) || "application/pdf".equals(contentType);

        if (!isImage && !isPdf) {
            throw new BadRequestException(
                    "Invalid file type. Only images (jpg, jpeg, png, webp) or PDF are allowed for vacancies.");
        }

        return store(file, subFolder);
    }

    public String storeDocumentOnly(MultipartFile file, String subFolder) {
        validateNotEmpty(file);
        String ext = getExtension(file.getOriginalFilename());
        String contentType = mime(file);

        if (!DOCUMENT_EXTENSIONS.contains(ext) && !DOCUMENT_MIME.contains(contentType)) {
            throw new BadRequestException(
                    "Invalid file type. Only documents (pdf, doc, docx, csv) are allowed. Images are not accepted.");
        }

        return store(file, subFolder);
    }

    public String storeGatedDocument(MultipartFile file, String subFolder) {
        return storeDocumentOnly(file, subFolder);
    }

    public String detectMediaType(MultipartFile file) {
        String ext = getExtension(file.getOriginalFilename());
        if (IMAGE_EXTENSIONS.contains(ext)) {
            return "IMAGE";
        }
        if (VIDEO_EXTENSIONS.contains(ext)) {
            return "VIDEO";
        }
        if ("pdf".equals(ext)) {
            return "PDF";
        }
        if ("csv".equals(ext)) {
            return "CSV";
        }
        if (DOCUMENT_EXTENSIONS.contains(ext)) {
            return "DOCUMENT";
        }
        String contentType = mime(file);
        if (IMAGE_MIME.contains(contentType)) {
            return "IMAGE";
        }
        if (VIDEO_MIME.contains(contentType)) {
            return "VIDEO";
        }
        if ("application/pdf".equals(contentType)) {
            return "PDF";
        }
        if (DOCUMENT_MIME.contains(contentType)) {
            return "DOCUMENT";
        }
        return "UNKNOWN";
    }

    public String storeBytes(byte[] data, String subFolder, String originalName) {
        if (data == null || data.length == 0) {
            throw new BadRequestException("File is empty");
        }
        String ext = "bin";
        if (originalName != null && originalName.contains(".")) {
            ext = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        }
        String contentType = switch (ext) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "gif" -> "image/gif";
            case "jpg", "jpeg" -> "image/jpeg";
            case "svg" -> "image/svg+xml";
            default -> "application/octet-stream";
        };
        try {
            String objectKey = trimSlash(subFolder) + "/" + UUID.randomUUID() + "." + ext;
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(new ByteArrayInputStream(data), data.length, -1)
                    .contentType(contentType)
                    .build());
            return toPublicUrl(objectKey);
        } catch (Exception e) {
            throw new BadRequestException("Failed to store file in MinIO: " + e.getMessage());
        }
    }

    public void deleteFile(String storedPathOrUrl) {
        String objectKey = extractObjectKey(storedPathOrUrl);
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
        } catch (Exception ignored) {
            // best-effort delete
        }
    }

    public InputStream openStream(String storedPathOrUrl) {
        String objectKey = extractObjectKey(storedPathOrUrl);
        if (objectKey == null || objectKey.isBlank()) {
            throw new BadRequestException("File path is missing");
        }
        try {
            return minioClient.getObject(GetObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
        } catch (Exception e) {
            throw new BadRequestException("Failed to read file from storage: " + e.getMessage());
        }
    }

    public String detectStoredContentType(String storedPathOrUrl) {
        String objectKey = extractObjectKey(storedPathOrUrl);
        if (objectKey == null || objectKey.isBlank()) {
            return "application/octet-stream";
        }
        try {
            StatObjectResponse stat = minioClient.statObject(StatObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
            if (stat.contentType() != null && !stat.contentType().isBlank()) {
                return stat.contentType();
            }
        } catch (Exception ignored) {
            // fall through
        }
        return "application/octet-stream";
    }

    public String extractObjectKey(String storedPathOrUrl) {
        if (storedPathOrUrl == null || storedPathOrUrl.isBlank()) {
            return null;
        }
        String value = storedPathOrUrl.trim();
        String base = trimSlash(publicUrl);
        if (value.startsWith(base + "/")) {
            return value.substring(base.length() + 1);
        }
        if (value.startsWith("http://") || value.startsWith("https://")) {
            int bucketIdx = value.indexOf("/" + bucket + "/");
            if (bucketIdx >= 0) {
                return value.substring(bucketIdx + bucket.length() + 2);
            }
        }
        if (value.startsWith("uploads/")) {
            return value.substring("uploads/".length());
        }
        return value.replace("\\", "/");
    }

    public String toPublicUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        if (objectKey.startsWith("http://") || objectKey.startsWith("https://")) {
            return objectKey;
        }
        return trimSlash(publicUrl) + "/" + objectKey.replace("\\", "/");
    }

    private String store(MultipartFile file, String subFolder) {
        try {
            String ext = getExtension(file.getOriginalFilename());
            String filename = UUID.randomUUID() + "." + ext;
            String objectKey = trimSlash(subFolder) + "/" + filename;
            String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                    ? file.getContentType()
                    : "application/octet-stream";

            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(file.getInputStream(), file.getSize(), -1)
                    .contentType(contentType)
                    .build());

            return toPublicUrl(objectKey);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Failed to store file in MinIO: " + e.getMessage());
        }
    }

    private void validateNotEmpty(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required and cannot be empty");
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            throw new BadRequestException("File must have a valid extension");
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private String mime(MultipartFile file) {
        return file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
    }

    private String trimSlash(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
