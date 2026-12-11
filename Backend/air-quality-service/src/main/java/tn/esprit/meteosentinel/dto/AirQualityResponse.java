package tn.esprit.meteosentinel.dto;

import java.time.Instant;
import java.util.UUID;

public record AirQualityResponse(
        UUID id, String cityCode, Instant validAt, Instant fetchedAt, String source,
        Integer europeanAqi, Double pm25, Double pm10, Double ozone) { }