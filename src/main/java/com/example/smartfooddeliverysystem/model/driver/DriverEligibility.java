package com.example.smartfooddeliverysystem.model.driver;
public record DriverEligibility(boolean eligible,String reason) {
    public static DriverEligibility accepted(){return new DriverEligibility(true,"");}
    public static DriverEligibility rejected(String reason){return new DriverEligibility(false,reason);}
}
