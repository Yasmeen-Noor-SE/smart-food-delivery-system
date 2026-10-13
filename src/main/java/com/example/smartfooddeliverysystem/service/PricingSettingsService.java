package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.PricingSettingsRepository;
public final class PricingSettingsService {
    private final PricingSettingsRepository repository;
    public PricingSettingsService(PricingSettingsRepository repository){this.repository=java.util.Objects.requireNonNull(repository);}
    public PricingSettings getForAdmin(User admin){requireAdmin(admin);return repository.get();}
    public PricingSettings save(User admin,PricingSettings settings){requireAdmin(admin);return repository.save(java.util.Objects.requireNonNull(settings));}
    private void requireAdmin(User actor){
        if(actor==null || actor.getId()==null || !actor.isActive() || actor.getRole()!=Role.ADMIN)
            throw new IllegalArgumentException("An active admin is required");
    }
}
