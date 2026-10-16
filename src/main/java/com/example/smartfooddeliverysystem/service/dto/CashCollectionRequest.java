package com.example.smartfooddeliverysystem.service.dto;

import java.math.BigDecimal;

public record CashCollectionRequest(BigDecimal cashReceived, boolean collectionConfirmed) { }
