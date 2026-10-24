package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import com.example.smartfooddeliverysystem.repository.storage.StorageException;
import java.io.File;
import java.util.UUID;
import java.util.logging.Logger;

public final class ManagerApplicationService {
    private static final Logger LOG = Logger.getLogger(ManagerApplicationService.class.getName());
    private final RestaurantOnboardingService onboarding;
    private final FileStorageService storage;
    public ManagerApplicationService(RestaurantOnboardingService onboarding, FileStorageService storage) {
        this.onboarding = onboarding; this.storage = storage;
    }
    public Restaurant apply(String email, String password, String fullName, String phone, String name,
                            String street, String city, double latitude, double longitude, File proof) {
        onboarding.validateApplication(email, password, fullName, phone, name, street, city, latitude, longitude);
        ProofFiles.validate(proof);
        String filename = proof.getName();
        String suffix = filename.substring(filename.lastIndexOf('.')).toLowerCase(java.util.Locale.ROOT);
        String url;
        try { url = storage.uploadFile(proof, "proofs/" + UUID.randomUUID() + suffix); }
        catch (StorageException e) { throw e; }
        catch (RuntimeException e) { throw new StorageException("Could not upload your proof. Your entries have been kept; please retry.", e); }
        try { return onboarding.applyAsManager(email, password, fullName, phone, name, street, city, latitude, longitude, url); }
        catch (RuntimeException failure) {
            try { if (!onboarding.proofIsInUse(email,url) && !storage.deleteFile(url)) LOG.warning("An unused proof could not be removed after application submission failed."); }
            catch (RuntimeException cleanup) { LOG.warning("Proof cleanup failed after an unsuccessful application submission."); }
            throw failure;
        }
    }
}
