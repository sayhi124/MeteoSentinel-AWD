package tn.esprit.meteosentinel.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "air_quality_snapshot",
        indexes = @Index(name = "idx_city_valid", columnList = "city_code,valid_at"))
public class AirQualitySnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "city_code", nullable = false, length = 40)
    private String cityCode;

    @Column(name = "valid_at", nullable = false)
    private Instant validAt;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @Column(nullable = false, length = 60)
    private String source;

    @OneToOne(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private PollutantReading reading;

    public UUID getId() { return id; }
    public String getCityCode() { return cityCode; }
    public void setCityCode(String cityCode) { this.cityCode = cityCode; }
    public Instant getValidAt() { return validAt; }
    public void setValidAt(Instant validAt) { this.validAt = validAt; }
    public Instant getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Instant fetchedAt) { this.fetchedAt = fetchedAt; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public PollutantReading getReading() { return reading; }
    public void setReading(PollutantReading reading) { this.reading = reading; }
}