package com.example.smartfooddeliverysystem.service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Properties;

public final class ApplicationTime {
    private static final ApplicationTime SYSTEM = configured();
    private final Clock clock;
    private final ZoneId zone;

    public ApplicationTime(Clock clock, ZoneId zone) {
        this.clock = Objects.requireNonNull(clock);
        this.zone = Objects.requireNonNull(zone);
    }

    public static ApplicationTime system() { return SYSTEM; }
    public Instant now() { return clock.instant(); }
    public ZoneId zone() { return zone; }
    public LocalDate today() { return now().atZone(zone).toLocalDate(); }

    private static ApplicationTime configured() {
        return configured(ApplicationTime.class.getResourceAsStream("/time.properties"));
    }

    static ApplicationTime configured(java.io.InputStream configuration) {
        Properties settings = new Properties();
        try (var input = configuration) {
            if (input == null) throw new IllegalStateException("time.properties not found");
            settings.load(input);
            return new ApplicationTime(Clock.systemUTC(), ZoneId.of(settings.getProperty("app.time-zone")));
        } catch (IOException | IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Invalid application timezone configuration", e);
        }
    }
}
