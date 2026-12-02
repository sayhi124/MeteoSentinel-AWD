package tn.esprit.meteosentinel.client;
import java.time.Instant;
public record WeatherReading(String cityCode,Double temperatureC,Double windKmh,Double precipitationMm,Instant validAt,Instant fetchedAt,String source,String dataKind){}
