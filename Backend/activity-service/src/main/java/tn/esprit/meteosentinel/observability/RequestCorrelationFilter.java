package tn.esprit.meteosentinel.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RequestCorrelationFilter extends OncePerRequestFilter {
    private static final Logger log=LoggerFactory.getLogger(RequestCorrelationFilter.class);
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        String incoming=request.getHeader("X-Correlation-Id");
        String correlationId=incoming!=null&&incoming.matches("[A-Za-z0-9_-]{1,64}")?incoming:UUID.randomUUID().toString();
        String previous=MDC.get("correlationId");
        MDC.put("correlationId",correlationId);response.setHeader("X-Correlation-Id",correlationId);
        long start=System.nanoTime();
        try {chain.doFilter(request,response);}
        finally {
            if(request.getRequestURI().startsWith("/api/activities/"))
                log.info("http_request method={} status={} durationMs={} correlationId={}",request.getMethod(),response.getStatus(),(System.nanoTime()-start)/1_000_000,correlationId);
            if(previous==null)MDC.remove("correlationId");else MDC.put("correlationId",previous);
        }
    }
}
