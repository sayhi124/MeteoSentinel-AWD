package tn.esprit.meteosentinel;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
@RestController
public class AuthConfigurationController {
 private final String issuer;
 public AuthConfigurationController(@Value("${security.issuer}")String issuer){this.issuer=issuer;}
 @GetMapping("/auth/config")public Map<String,String> config(){
  int separator=issuer.lastIndexOf("/realms/");
  return Map.of("serverUrl",issuer.substring(0,separator),"realm",issuer.substring(separator+8),"clientId","meteosentinel-web");
 }
}
