package tn.esprit.meteosentinel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record EventRecordDTO(
    UUID eventId,
    @NotBlank(message = "eventType est obligatoire") String eventType,
    @NotNull(message = "validAt est obligatoire") Instant validAt
) {}
