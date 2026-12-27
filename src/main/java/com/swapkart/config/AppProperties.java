package com.swapkart.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Google google = new Google();
    private CloudinaryProps cloudinary = new CloudinaryProps();
    private Upload upload = new Upload();
    private Cors cors = new Cors();
    private Seed seed = new Seed();

    @Getter
    @Setter
    public static class Jwt {
        private String secret = "";
        private long expirationMs = 86400000L;
        private String cookieName = "SWAP_TOKEN";
        private String cookiePath = "/";
        private String cookieDomain = "";
        private String cookieSameSite = "Lax";
        private boolean cookieSecure = false;
    }

    @Getter
    @Setter
    public static class Google {
        private String mapsApiKey = "";
        private String routesApiKey = "";

        public boolean isConfigured() {
            return mapsApiKey != null && !mapsApiKey.isBlank();
        }

        public boolean isRoutesConfigured() {
            return (routesApiKey != null && !routesApiKey.isBlank()) || isConfigured();
        }

        public String getEffectiveRoutesApiKey() {
            if (routesApiKey != null && !routesApiKey.isBlank()) {
                return routesApiKey.trim();
            }
            return mapsApiKey != null ? mapsApiKey.trim() : "";
        }
    }

    @Getter
    @Setter
    public static class CloudinaryProps {
        private String cloudName = "";
        private String apiKey = "";
        private String apiSecret = "";

        public boolean isConfigured() {
            return cloudName != null && !cloudName.isBlank()
                    && apiKey != null && !apiKey.isBlank()
                    && apiSecret != null && !apiSecret.isBlank();
        }
    }

    @Getter
    @Setter
    public static class Upload {
        private String localDir = "uploads";
        private int maxImagesPerProduct = 6;
        private long maxFileSizeBytes = 5L * 1024 * 1024;
    }

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigins = "http://localhost:8080";
    }

    @Getter
    @Setter
    public static class Seed {
        private boolean demoData = false;
        private String adminEmail = "admin@swapkart.local";
        private String adminPassword = "";
    }
}
