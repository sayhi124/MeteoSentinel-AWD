package tn.esprit.service_forecast;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ForecastRunRepository extends MongoRepository<ForecastRun, UUID> {
    Optional<ForecastRun> findFirstByCityCodeOrderByIssuedAtDescIdDesc(String cityCode);

    List<ForecastRun> findByCityCodeOrderByIssuedAtDescIdDesc(String cityCode);
}
