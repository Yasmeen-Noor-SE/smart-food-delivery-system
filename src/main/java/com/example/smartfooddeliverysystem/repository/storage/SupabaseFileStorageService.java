package com.example.smartfooddeliverysystem.repository.storage;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.Properties;

public class SupabaseFileStorageService implements FileStorageService {

    private static final String BUCKET_NAME = "restaurant-files";

    private final String supabaseUrl;
    private final String apiKey;
    private final HttpClient httpClient;

    public SupabaseFileStorageService() {
        Properties props = loadProperties();
        this.supabaseUrl = props.getProperty("supabase.url");
        this.apiKey = props.getProperty("supabase.apikey");
        this.httpClient = HttpClient.newHttpClient();
    }

    @Override
    public String uploadFile(File file, String destinationPath) {
        try {
            String uploadUrl = supabaseUrl + "/storage/v1/object/" + BUCKET_NAME + "/" + destinationPath;
            byte[] fileBytes = Files.readAllBytes(file.toPath());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(uploadUrl))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("apikey", apiKey)
                    .header("Content-Type", Files.probeContentType(file.toPath()))
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(fileBytes))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new RuntimeException("Upload failed: " + response.statusCode() + " - " + response.body());
            }

            return supabaseUrl + "/storage/v1/object/public/" + BUCKET_NAME + "/" + destinationPath;

        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("Failed to upload file to storage", e);
        }
    }

    private Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new RuntimeException("application.properties not found");
            }
            props.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load application.properties", e);
        }
        return props;
    }
}