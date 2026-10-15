package com.example.smartfooddeliverysystem.model.order;

public record FulfillmentSettings(int preparationLeadMinutes, int confirmationLeadMinutes, long version) {
    public FulfillmentSettings(int preparationLeadMinutes, long version) {
        this(preparationLeadMinutes, Math.max(120, preparationLeadMinutes + 30), version);
    }
    public FulfillmentSettings {
        if (preparationLeadMinutes < 1 || preparationLeadMinutes > 1440)
            throw new IllegalArgumentException("Preparation lead time must be 1–1440 minutes");
        if (confirmationLeadMinutes <= preparationLeadMinutes || confirmationLeadMinutes > 10080)
            throw new IllegalArgumentException("Confirmation lead time must exceed preparation lead time and be at most 10080 minutes");
        if (version < 0) throw new IllegalArgumentException("Invalid settings version");
    }
}
