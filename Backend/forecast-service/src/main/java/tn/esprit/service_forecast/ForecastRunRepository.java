package tn.esprit.service_forecast;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ForecastRunRepository extends MongoRepository<ForecastRun, UUID> {
    Optional<ForecastRun> findFirstByCityCodeAndDeletedNotOrderByIssuedAtDescIdDesc(String cityCode, Boolean deleted);

    List<ForecastRun> findByCityCodeAndDeletedNotOrderByIssuedAtDescIdDesc(String cityCode, Boolean deleted);
}
