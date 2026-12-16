package com.example.smartfooddeliverysystem.repository.storage;
import java.io.UncheckedIOException;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Properties;

public class FileStorageService {
    private static final String BUCKET_NAME = "restaurant-files";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private final String supabaseUrl;
    private final String apiKey;
    private final HttpClient httpClient;

    public FileStorageService() {
        this(loadProperties(), HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }
    public FileStorageService(Properties properties, HttpClient client) {
        this.supabaseUrl = stripTrailingSlashes(properties.getProperty("supabase.url", ""));
        this.apiKey = properties.getProperty("supabase.apikey", "");
        this.httpClient = client;
    }

    static String stripTrailingSlashes(String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }
        return url.substring(0, end);
    }

    private String encodedPath(String path) {
        if (path == null || path.isBlank() || path.startsWith("/") || java.util.Arrays.asList(path.split("/")).contains(".."))
            throw new UncheckedIOException("Invalid upload destination.", new java.io.IOException("Invalid upload destination."));
        try { return new URI(null, null, "/" + path, null).getRawPath().substring(1); }
        catch (URISyntaxException e) { throw new UncheckedIOException("Invalid upload destination.", new java.io.IOException(e)); }
    }
    private HttpRequest.Builder request(String url) {
        if (supabaseUrl.isBlank() || apiKey.isBlank()) throw new UncheckedIOException("Storage is not configured. Contact the administrator.", new java.io.IOException("Storage is not configured. Contact the administrator."));
        return HttpRequest.newBuilder(URI.create(url)).timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + apiKey).header("apikey", apiKey);
    }
    public String uploadFile(File file, String destinationPath) {
        if (file == null || !file.isFile() || file.length() == 0 || file.length() > 10L * 1024 * 1024)
            throw new UncheckedIOException("Choose a non-empty file no larger than 10 MB.", new java.io.IOException("Choose a non-empty file no larger than 10 MB."));
        try {
            String path = encodedPath(destinationPath);
            String contentType = Files.probeContentType(file.toPath());
            HttpRequest upload = request(supabaseUrl + "/storage/v1/object/" + BUCKET_NAME + "/" + path)
                    .header("Content-Type", contentType == null ? "application/octet-stream" : contentType)
                    .POST(HttpRequest.BodyPublishers.ofFile(file.toPath())).build();
            HttpResponse<Void> response = httpClient.send(upload, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new UncheckedIOException("File upload failed (HTTP " + response.statusCode() + "). Check storage access and try again.", new java.io.IOException("File upload failed (HTTP " + response.statusCode() + "). Check storage access and try again."));
            return supabaseUrl + "/storage/v1/object/public/" + BUCKET_NAME + "/" + path;
        } catch (HttpTimeoutException e) {
            throw new UncheckedIOException("Storage did not respond in time. Your entries have been kept; please try again later.", new java.io.IOException(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();throw new UncheckedIOException("File upload was interrupted. Please try again.", new java.io.IOException(e));
        } catch (IOException e) { throw new UncheckedIOException("Cannot reach storage to upload the file. Check your connection or try again later.", new java.io.IOException(e)); }
    }
    public boolean deleteFile(String publicUrl) {
        String prefix = supabaseUrl + "/storage/v1/object/public/" + BUCKET_NAME + "/";
        if (publicUrl == null || !publicUrl.startsWith(prefix)) return false;
        try {
            HttpRequest delete = request(supabaseUrl + "/storage/v1/object/" + BUCKET_NAME + "/" + publicUrl.substring(prefix.length())).DELETE().build();
            int status = httpClient.send(delete, HttpResponse.BodyHandlers.discarding()).statusCode();
            return status >= 200 && status < 300;
        } catch (InterruptedException e) { Thread.currentThread().interrupt();return false; }
        catch (IOException | RuntimeException e) { return false; }
    }
    private static Properties loadProperties() {
        Properties properties = new Properties();
        try (InputStream input = FileStorageService.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) properties.load(input);
            return properties;
        } catch (IOException e) { throw new UncheckedIOException("Could not read storage configuration.", new java.io.IOException(e)); }
    }
}
