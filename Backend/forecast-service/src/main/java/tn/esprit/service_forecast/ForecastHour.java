package tn.esprit.service_forecast;

import java.time.Instant;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ForecastHour(
        @NotNull Instant validAt,
        @NotNull @PositiveOrZero Double rainMm,
        @NotNull Double apparentC) {
}
