package com.example.smartfooddeliverysystem.model.order;
public record FulfillmentSettings(int preparationLeadMinutes,long version) {
    public FulfillmentSettings {if(preparationLeadMinutes<1 || preparationLeadMinutes>1440 || version<0)throw new IllegalArgumentException("Preparation lead time must be 1–1440 minutes");}
}
