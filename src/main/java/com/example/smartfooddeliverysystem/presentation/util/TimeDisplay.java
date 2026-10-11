package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.service.ApplicationTime;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class TimeDisplay {
    private final ApplicationTime time;
    public TimeDisplay(ApplicationTime time) { this.time = Objects.requireNonNull(time); }
    public LocalDate day(Instant instant) { return instant.atZone(time.zone()).toLocalDate(); }
    public String orderDate(Instant instant) {
        return instant == null ? "N/A" : instant.atZone(time.zone()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }
    public String applicationAge(Instant instant) {
        if (instant == null) return "Applied time unavailable";
        long minutes = minutesAgo(instant);
        if (minutes == 0) return "Applied just now";
        if (minutes < 60) return "Applied " + minutes + "m ago";
        if (minutes < 1440) return "Applied " + minutes / 60 + "h ago";
        return "Applied " + minutes / 1440 + "d ago";
    }
    public String notificationTime(Instant instant) {
        long minutes = minutesAgo(instant);
        if (minutes == 0) return "Just now";
        if (minutes < 60) return minutes + " minute" + (minutes == 1 ? "" : "s") + " ago";
        return instant.atZone(time.zone()).format(DateTimeFormatter.ofPattern("MMM d, h:mm a"));
    }
    public String dayHeading(Instant instant) {
        LocalDate day = day(instant), today = time.today();
        return day.equals(today) ? "Today" : day.equals(today.minusDays(1)) ? "Yesterday"
                : day.format(DateTimeFormatter.ofPattern("MMM d, yyyy"));
    }
    private long minutesAgo(Instant instant) { return Math.max(0, Duration.between(instant, time.now()).toMinutes()); }
}
