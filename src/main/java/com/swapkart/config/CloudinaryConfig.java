package com.swapkart.config;

import com.cloudinary.Cloudinary;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class CloudinaryConfig {

    private final AppProperties appProperties;

    @Bean
    public Cloudinary cloudinary() {
        AppProperties.CloudinaryProps props = appProperties.getCloudinary();
        if (props.isConfigured()) {
            log.info("Cloudinary configured for cloud '{}'", props.getCloudName());
            return new Cloudinary(Map.of(
                    "cloud_name", props.getCloudName(),
                    "api_key", props.getApiKey(),
                    "api_secret", props.getApiSecret(),
                    "secure", true
            ));
        }
        log.warn("Cloudinary credentials not provided (CLOUDINARY_CLOUD_NAME / CLOUDINARY_API_KEY / CLOUDINARY_API_SECRET). Using safe local upload storage fallback.");
        return null;
    }
}
