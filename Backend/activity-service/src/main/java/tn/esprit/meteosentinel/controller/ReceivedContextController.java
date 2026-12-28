package tn.esprit.meteosentinel.controller;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.repository.QdrantContextStore;
@RestController
public class ReceivedContextController {
 private final QdrantContextStore store;
 public ReceivedContextController(QdrantContextStore store){this.store=store;}
 @GetMapping("/api/activities/received-context")public List<JsonNode> context(){return store.list("").stream().filter(e->e.has("producer")).toList();}
}
