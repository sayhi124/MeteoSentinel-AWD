package tn.esprit.meteosentinel;
import java.util.Map;
import org.springframework.boot.actuate.health.*;
import org.springframework.stereotype.Component;
@Component("clickHouse")
public class ClickHouseHealthIndicator extends AbstractHealthIndicator {
 private final ClickHouseStore store;
 public ClickHouseHealthIndicator(ClickHouseStore store){this.store=store;}
 @Override protected void doHealthCheck(Health.Builder builder){store.rows("SELECT 1 AS alive",Map.of());builder.up().withDetail("database","ClickHouse");}
}
