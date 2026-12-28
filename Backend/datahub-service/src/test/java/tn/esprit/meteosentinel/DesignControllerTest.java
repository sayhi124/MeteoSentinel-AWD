package tn.esprit.meteosentinel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DesignControllerTest {
 @Test void explicitlyDeclaresInMemoryCrud() {var d=new DesignController().design();assertEquals("datahub-service",d.get("service"));assertEquals(true,d.get("businessImplemented"));assertEquals(false,d.get("databaseConnected"));}
 @Test void plannedBusinessReturns501() {assertEquals(501,new DesignController().planned().getStatusCode().value());}
}
