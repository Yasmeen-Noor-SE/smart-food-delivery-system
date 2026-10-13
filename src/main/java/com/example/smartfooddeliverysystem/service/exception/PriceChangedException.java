package com.example.smartfooddeliverysystem.service.exception;

public final class PriceChangedException extends OrderValidationException {
    public PriceChangedException(){super("The price breakdown changed. Review the updated bill and place the order again.");}
}
