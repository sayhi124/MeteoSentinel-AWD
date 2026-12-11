package tn.esprit.meteosentinel.entity;


import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "pollutant_reading")
public class PollutantReading {

    @Id
    @Column(name = "snapshot_id")
    private UUID snapshotId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "snapshot_id")
    private AirQualitySnapshot snapshot;

    @Column(name = "european_aqi")
    private Integer europeanAqi;
    private Double pm25;
    private Double pm10;
    private Double ozone;

    public UUID getSnapshotId() { return snapshotId; }
    public AirQualitySnapshot getSnapshot() { return snapshot; }
    public void setSnapshot(AirQualitySnapshot snapshot) { this.snapshot = snapshot; }
    public Integer getEuropeanAqi() { return europeanAqi; }
    public void setEuropeanAqi(Integer europeanAqi) { this.europeanAqi = europeanAqi; }
    public Double getPm25() { return pm25; }
    public void setPm25(Double pm25) { this.pm25 = pm25; }
    public Double getPm10() { return pm10; }
    public void setPm10(Double pm10) { this.pm10 = pm10; }
    public Double getOzone() { return ozone; }
    public void setOzone(Double ozone) { this.ozone = ozone; }
}