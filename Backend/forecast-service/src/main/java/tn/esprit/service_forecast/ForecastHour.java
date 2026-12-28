package tn.esprit.service_forecast;
import java.time.Instant;
import jakarta.validation.constraints.*;
public record ForecastHour(@NotNull Instant validAt,@NotNull @PositiveOrZero Double rainMm,@NotNull Double apparentC,@PositiveOrZero Double windKmh){
 public ForecastHour(Instant validAt,Double rainMm,Double apparentC){this(validAt,rainMm,apparentC,null);}
}
