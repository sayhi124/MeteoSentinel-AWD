package tn.esprit.meteosentinel.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.meteosentinel.entity.AirQualitySnapshot;

public interface AirQualityRepository extends JpaRepository<AirQualitySnapshot, UUID> {
    Optional<AirQualitySnapshot> findFirstByCityCodeOrderByValidAtDesc(String cityCode);
    List<AirQualitySnapshot> findTop100ByCityCodeOrderByValidAtDesc(String cityCode);
}