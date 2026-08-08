package com.autojobapply.resume.storage;

import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.ApiException;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SupabaseStorageClient implements ObjectStorageClient {

    private final AppProperties appProperties;
    private final Environment environment;
    private final OkHttpClient httpClient;
    private final ConcurrentHashMap<String, byte[]> localFallback = new ConcurrentHashMap<>();

    public SupabaseStorageClient(AppProperties appProperties, Environment environment) {
        this.appProperties = appProperties;
        this.environment = environment;
        this.httpClient = new OkHttpClient.Builder()
                .callTimeout(Duration.ofSeconds(60))
                .build();
    }

    @Override
    public void upload(String path, byte[] content, String contentType) {
        String baseUrl = appProperties.getSupabase().getUrl();
        String serviceKey = appProperties.getSupabase().getServiceRoleKey();
        if (baseUrl == null || baseUrl.isBlank() || serviceKey == null || serviceKey.isBlank()) {
            if (isProd()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_NOT_CONFIGURED",
                        "Object storage is not configured for production");
            }
            localFallback.put(path, content);
            return;
        }
        String bucket = appProperties.getSupabase().getStorageBucket();
        String url = trimSlash(baseUrl) + "/storage/v1/object/" + bucket + "/" + path;
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + serviceKey)
                .header("apikey", serviceKey)
                .put(RequestBody.create(content, MediaType.parse(contentType == null ? "application/octet-stream" : contentType)))
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_UPLOAD_FAILED", "Failed to upload resume to storage");
            }
            localFallback.put(path, content);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_UPLOAD_FAILED", "Failed to upload resume to storage");
        }
    }

    @Override
    public byte[] download(String path) {
        byte[] cached = localFallback.get(path);
        if (cached != null) {
            return cached;
        }
        String baseUrl = appProperties.getSupabase().getUrl();
        String serviceKey = appProperties.getSupabase().getServiceRoleKey();
        if (baseUrl == null || baseUrl.isBlank() || serviceKey == null || serviceKey.isBlank()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "STORAGE_OBJECT_MISSING", "Stored resume object not found");
        }
        String bucket = appProperties.getSupabase().getStorageBucket();
        String url = trimSlash(baseUrl) + "/storage/v1/object/" + bucket + "/" + path;
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + serviceKey)
                .header("apikey", serviceKey)
                .get()
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_DOWNLOAD_FAILED", "Failed to download resume from storage");
            }
            return response.body().bytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_DOWNLOAD_FAILED", "Failed to download resume from storage");
        }
    }

    private boolean isProd() {
        return Arrays.asList(environment.getActiveProfiles()).contains("prod");
    }

    private static String trimSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
