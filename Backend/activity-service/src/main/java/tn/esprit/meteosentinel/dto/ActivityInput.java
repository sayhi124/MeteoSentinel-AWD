package tn.esprit.meteosentinel.dto;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
public record ActivityInput(
 @NotBlank @Size(max=100) String name,
 @NotBlank @Size(max=2000) String description,
 @NotNull Category category,
 @NotNull @Min(5) @Max(1440) Integer durationMinutes,
 @NotNull @DecimalMin("-50") @DecimalMax("60") Double minTemperatureC,
 @NotNull @DecimalMin("-50") @DecimalMax("60") Double maxTemperatureC,
 @NotNull @DecimalMin("0") @DecimalMax("200") Double maxWindKmh,
 @NotNull @DecimalMin("0") @DecimalMax("200") Double maxRainMm,
 @NotNull @Size(max=10) List<@NotBlank @Size(max=40) String> tags) {
 public enum Category {WALK,RUN,CYCLE,OTHER}
 @AssertTrue(message="minTemperatureC must not exceed maxTemperatureC")
 @JsonIgnore
 public boolean isTemperatureRangeValid(){return minTemperatureC==null||maxTemperatureC==null||minTemperatureC<=maxTemperatureC;}
}
