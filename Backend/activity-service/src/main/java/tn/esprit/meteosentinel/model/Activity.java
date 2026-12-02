package tn.esprit.meteosentinel.model;
import tn.esprit.meteosentinel.dto.ActivityInput;
import java.time.Instant;
import java.util.UUID;
public record Activity(UUID id,ActivityInput details,Instant createdAt,Instant updatedAt,String embeddingStatus) {}
