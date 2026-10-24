package com.example.smartfooddeliverysystem.repository.storage;

import java.io.File;

public interface FileStorageService {

    String uploadFile(File file, String destinationPath);

    default boolean deleteFile(String publicUrl) { return false; }

}
