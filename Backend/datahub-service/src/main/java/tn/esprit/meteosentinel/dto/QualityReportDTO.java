package tn.esprit.meteosentinel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.meteosentinel.model.CheckResult;

import java.util.UUID;

public record QualityReportDTO(
    UUID recordId,
    @NotBlank(message = "checkCode est obligatoire") String checkCode,
    @NotNull(message = "result est obligatoire") CheckResult result
) {}
