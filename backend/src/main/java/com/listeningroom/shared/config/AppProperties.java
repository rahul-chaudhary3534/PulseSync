package com.listeningroom.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private Admin admin = new Admin();
    private RoomDefaults room = new RoomDefaults();
    private Storage storage = new Storage();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public Admin getAdmin() {
        return admin;
    }

    public void setAdmin(Admin admin) {
        this.admin = admin;
    }

    public RoomDefaults getRoom() {
        return room;
    }

    public void setRoom(RoomDefaults room) {
        this.room = room;
    }

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public static class Jwt {
        private String secret = "";
        private long expirationMs = 86400000L;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Admin {
        private String bootstrapKey = "";

        public String getBootstrapKey() {
            return bootstrapKey;
        }

        public void setBootstrapKey(String bootstrapKey) {
            this.bootstrapKey = bootstrapKey;
        }
    }

    public static class RoomDefaults {
        private int defaultMaxMembers = 25;
        private int defaultInviteExpirationHours = 24;

        public int getDefaultMaxMembers() {
            return defaultMaxMembers;
        }

        public void setDefaultMaxMembers(int defaultMaxMembers) {
            this.defaultMaxMembers = defaultMaxMembers;
        }

        public int getDefaultInviteExpirationHours() {
            return defaultInviteExpirationHours;
        }

        public void setDefaultInviteExpirationHours(int defaultInviteExpirationHours) {
            this.defaultInviteExpirationHours = defaultInviteExpirationHours;
        }
    }

    public static class Storage {
        private String uploadDir = "./data/uploads";

        public String getUploadDir() {
            return uploadDir;
        }

        public void setUploadDir(String uploadDir) {
            this.uploadDir = uploadDir;
        }
    }
}
