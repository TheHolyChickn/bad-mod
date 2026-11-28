package dev.badmod.core;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ApiRequestGateTest {
    @Test void openingMenusRepeatedlyCannotBypassTheFiveMinuteLimit(){
        var gate=new ApiRequestGate(0);assertTrue(gate.begin(1000));
        assertFalse(gate.begin(400000)); // Even after the interval, only one in flight.
        gate.complete();assertFalse(gate.begin(300999));assertTrue(gate.begin(301000));
        var restarted=new ApiRequestGate(gate.nextAllowed());assertFalse(restarted.begin(400000));
    }
    @Test void rateLimitBackoffNeverShortensExistingCooldown(){
        var gate=new ApiRequestGate(0);gate.begin(1000);gate.backoff(1000,900000);gate.complete();
        gate.backoff(2000,300000);assertFalse(gate.begin(900999));assertTrue(gate.begin(901000));
    }
}
