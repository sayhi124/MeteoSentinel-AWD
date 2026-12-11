package tn.esprit.meteosentinel.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.meteosentinel.dto.AirQualityRequest;
import tn.esprit.meteosentinel.dto.AirQualityResponse;
import tn.esprit.meteosentinel.entity.AirQualitySnapshot;
import tn.esprit.meteosentinel.entity.PollutantReading;
import tn.esprit.meteosentinel.repository.AirQualityRepository;

@Service
@Profile("databases")
public class AirQualityService {

    private final AirQualityRepository repository;

    public AirQualityService(AirQualityRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public AirQualityResponse create(AirQualityRequest r) {
        AirQualitySnapshot s = new AirQualitySnapshot();
        s.setFetchedAt(Instant.now());
        apply(s, r);
        return toResponse(repository.save(s));
    }

    @Transactional(readOnly = true)
    public AirQualityResponse latest(String cityCode) {
        return repository.findFirstByCityCodeOrderByValidAtDesc(cityCode)
                .map(this::toResponse)
                .orElseThrow(() -> notFound("Aucune mesure pour " + cityCode));
    }

    @Transactional(readOnly = true)
    public List<AirQualityResponse> history(String cityCode) {
        return repository.findTop100ByCityCodeOrderByValidAtDesc(cityCode).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public AirQualityResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public AirQualityResponse update(UUID id, AirQualityRequest r) {
        AirQualitySnapshot s = find(id);
        apply(s, r);
        return toResponse(repository.save(s));
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private AirQualitySnapshot find(UUID id) {
        return repository.findById(id).orElseThrow(() -> notFound("Mesure introuvable : " + id));
    }

    private void apply(AirQualitySnapshot s, AirQualityRequest r) {
        s.setCityCode(r.cityCode().trim());
        s.setValidAt(r.validAt());
        s.setSource(r.source().trim());
        PollutantReading p = s.getReading();
        if (p == null) {
            p = new PollutantReading();
            p.setSnapshot(s);
            s.setReading(p);
        }
        p.setEuropeanAqi(r.europeanAqi());
        p.setPm25(r.pm25());
        p.setPm10(r.pm10());
        p.setOzone(r.ozone());
    }

    private AirQualityResponse toResponse(AirQualitySnapshot s) {
        PollutantReading p = s.getReading();
        return new AirQualityResponse(s.getId(), s.getCityCode(), s.getValidAt(), s.getFetchedAt(),
                s.getSource(),
                p == null ? null : p.getEuropeanAqi(), p == null ? null : p.getPm25(),
                p == null ? null : p.getPm10(), p == null ? null : p.getOzone());
    }

    private ResponseStatusException notFound(String msg) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, msg);
    }
}