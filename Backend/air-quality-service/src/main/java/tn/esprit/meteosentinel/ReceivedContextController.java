package tn.esprit.meteosentinel;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.SqlContextInbox;
@RestController
public class ReceivedContextController {
 private final SqlContextInbox inbox;
 public ReceivedContextController(SqlContextInbox inbox){this.inbox=inbox;}
 @GetMapping("/api/air-quality/received-context") public List<JsonNode> context(){return inbox.list();}
}
