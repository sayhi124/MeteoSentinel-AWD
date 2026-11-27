package tn.esprit.meteosentinel.observability;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.junit.jupiter.api.Assertions.*;

class RequestCorrelationFilterTest {
    @Test void keepsValidCorrelationAndClearsThreadContext()throws Exception{
        var req=new MockHttpServletRequest("GET","/api/activities/hello");req.addHeader("X-Correlation-Id","request_123");
        var res=new MockHttpServletResponse();
        new RequestCorrelationFilter().doFilter(req,res,(a,b)->assertEquals("request_123",MDC.get("correlationId")));
        assertEquals("request_123",res.getHeader("X-Correlation-Id"));assertNull(MDC.get("correlationId"));
    }
    @Test void rejectsLogInjectionAndRestoresPreviousContextOnFailure()throws Exception{
        MDC.put("correlationId","outer-request");
        try{
            var req=new MockHttpServletRequest("GET","/api/activities/hello");req.addHeader("X-Correlation-Id","invalid\r\nFORGED");
            var res=new MockHttpServletResponse();
            assertThrows(jakarta.servlet.ServletException.class,()->new RequestCorrelationFilter().doFilter(req,res,(a,b)->{throw new jakarta.servlet.ServletException("test");}));
            assertTrue(res.getHeader("X-Correlation-Id").matches("[a-f0-9-]{36}"));assertEquals("outer-request",MDC.get("correlationId"));
        }finally{MDC.remove("correlationId");}
    }
}
