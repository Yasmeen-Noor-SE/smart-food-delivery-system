package com.example.smartfooddeliverysystem.model.promotion;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

public record Promotion(Long id, Long restaurantId, String code, BigDecimal percentage,
        BigDecimal minimumSubtotal, BigDecimal maximumDiscount, LocalDate expiresOn, boolean active, long version) {
    public Promotion {
        if(restaurantId==null || restaurantId<=0) throw new IllegalArgumentException("A restaurant is required");
        code=normalize(code);
        if(!code.matches("[A-Z0-9]{3,24}")) throw new IllegalArgumentException("Code must contain 3–24 letters or numbers");
        Objects.requireNonNull(percentage,"Discount percentage is required");
        if(percentage.signum()<=0 || percentage.compareTo(new BigDecimal("100"))>0)
            throw new IllegalArgumentException("Discount percentage must be greater than 0 and at most 100");
        percentage=percentage.setScale(2,RoundingMode.HALF_UP);
        if(percentage.signum()==0) throw new IllegalArgumentException("Discount percentage is too small");
        minimumSubtotal=money(minimumSubtotal);
        if(maximumDiscount!=null) {
            maximumDiscount=money(maximumDiscount);
            if(maximumDiscount.signum()==0) throw new IllegalArgumentException("Maximum discount must be greater than zero");
        }
        Objects.requireNonNull(expiresOn,"Expiry date is required");
        if(version<0) throw new IllegalArgumentException("Invalid promotion version");
    }
    public static String normalize(String code) { return code==null?"":code.trim().toUpperCase(Locale.ROOT); }
    private static BigDecimal money(BigDecimal amount) {
        if(amount==null || amount.signum()<0 || amount.compareTo(new BigDecimal("1000000"))>0)
            throw new IllegalArgumentException("Invalid promotion amount");
        return amount.setScale(2,RoundingMode.HALF_UP);
    }
}
