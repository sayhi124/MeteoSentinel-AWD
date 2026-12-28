package tn.esprit.meteosentinel.config;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
@Configuration
public class SecurityConfiguration {
 @Bean @Profile("!secure") SecurityFilterChain local(HttpSecurity http)throws Exception {return http.csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().permitAll()).build();}
 @Bean @Profile("secure") SecurityFilterChain secure(HttpSecurity http)throws Exception {return http.csrf(c->c.disable()).authorizeHttpRequests(a->a.requestMatchers("/actuator/health","/actuator/health/**","/actuator/info","/api/*/design","/v3/api-docs","/v3/api-docs/**").permitAll().requestMatchers("/actuator/metrics","/actuator/metrics/**","/actuator/loggers","/actuator/loggers/**").hasAuthority("SCOPE_observability").requestMatchers(HttpMethod.POST,"/api/activities","/api/activities/**").hasAuthority("SCOPE_activity.write").requestMatchers(HttpMethod.PUT,"/api/activities/**").hasAuthority("SCOPE_activity.write").requestMatchers(HttpMethod.DELETE,"/api/activities/**").hasAuthority("SCOPE_activity.write").anyRequest().authenticated()).oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(tn.esprit.integration.SecurityRoles.converter()))).build();}
 @Bean @Profile("secure") JwtDecoder decoder(@Value("${security.issuer}")String issuer,@Value("${security.jwk-set-uri}")String jwks){
  var d=NimbusJwtDecoder.withJwkSetUri(jwks).build();
  OAuth2TokenValidator<Jwt> audience=jwt->jwt.getAudience().contains("meteosentinel-api")?OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Audience invalide",null));
  d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),audience));return d;
 }
}
