package com.swapkart.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.swapkart.config.AppProperties;
import com.swapkart.exception.BadRequestException;
import com.swapkart.util.FileValidationUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class ImageStorageService {

    private final Cloudinary cloudinary;
    private final AppProperties appProperties;

    public ImageStorageService(@Autowired(required = false) Cloudinary cloudinary, AppProperties appProperties) {
        this.cloudinary = cloudinary;
        this.appProperties = appProperties;
    }

    public boolean isCloudinaryEnabled() {
        return cloudinary != null;
    }

    public StoredImage storeImage(MultipartFile file, String folder) {
        String ext = FileValidationUtils.validateAndExtractExtension(file, appProperties.getUpload().getMaxFileSizeBytes());
        if (cloudinary != null) {
            return uploadToCloudinary(file, folder);
        }
        return uploadLocally(file, folder, ext);
    }

    @SuppressWarnings("unchecked")
    private StoredImage uploadToCloudinary(MultipartFile file, String folder) {
        try {
            Map<String, Object> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "folder", "swapkart/" + folder,
                    "resource_type", "image"
            ));
            String url = String.valueOf(result.get("secure_url"));
            String publicId = String.valueOf(result.get("public_id"));
            return new StoredImage(url, publicId);
        } catch (IOException ex) {
            log.error("Cloudinary upload failed", ex);
            throw new BadRequestException("Failed to upload image to Cloudinary. Please try again.");
        }
    }

    private StoredImage uploadLocally(MultipartFile file, String folder, String ext) {
        try {
            Path root = Paths.get(appProperties.getUpload().getLocalDir()).toAbsolutePath().normalize();
            Path targetDir = root.resolve(folder).normalize();
            if (!targetDir.startsWith(root)) {
                throw new BadRequestException("Invalid upload folder.");
            }
            Files.createDirectories(targetDir);
            String filename = UUID.randomUUID() + ext;
            Path targetFile = targetDir.resolve(filename).normalize();
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);
            return new StoredImage("/uploads/" + folder + "/" + filename, "local:" + folder + "/" + filename);
        } catch (IOException ex) {
            log.error("Local image upload failed", ex);
            throw new BadRequestException("Failed to save uploaded image.");
        }
    }

    public void deleteImage(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        if (publicId.startsWith("local:")) {
            try {
                String relative = publicId.substring("local:".length());
                Path root = Paths.get(appProperties.getUpload().getLocalDir()).toAbsolutePath().normalize();
                Path target = root.resolve(relative).normalize();
                if (target.startsWith(root)) {
                    Files.deleteIfExists(target);
                }
            } catch (IOException ex) {
                log.warn("Could not delete local image {}: {}", publicId, ex.getMessage());
            }
            return;
        }
        if (cloudinary != null) {
            try {
                cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            } catch (Exception ex) {
                log.warn("Could not delete Cloudinary asset {}: {}", publicId, ex.getMessage());
            }
        }
    }

    public record StoredImage(String url, String publicId) {
    }
}
