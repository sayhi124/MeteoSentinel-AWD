package tn.esprit.integration;
import java.util.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.*;
public final class SecurityRoles {
 private SecurityRoles(){}
 public static JwtAuthenticationConverter converter(){
  var converter=new JwtAuthenticationConverter();var scopes=new JwtGrantedAuthoritiesConverter();
  converter.setJwtGrantedAuthoritiesConverter(jwt->{
   Collection<GrantedAuthority> result=new ArrayList<>(scopes.convert(jwt));
   Map<String,Object> access=jwt.getClaimAsMap("realm_access");
   if(access!=null&&access.get("roles") instanceof Collection<?> roles)for(Object role:roles)result.add(new SimpleGrantedAuthority("ROLE_"+role));
   return result;
  });return converter;
 }
}
