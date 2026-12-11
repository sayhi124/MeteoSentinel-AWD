package tn.esprit.meteosentinel.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public record AirQualityRequest(
        @NotBlank @Size(max = 40) String cityCode,
        @NotNull Instant validAt,
        @NotBlank @Size(max = 60) String source,
        @Min(0) Integer europeanAqi,
        @PositiveOrZero Double pm25,
        @PositiveOrZero Double pm10,
        @PositiveOrZero Double ozone) { }