package dev.badmod.core;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FixedFeesTest {
    @Test void oldTaxAndMarketOverridesCannotAffectNewRules(){
        var config=JsonFiles.GSON.fromJson("{\"bazaarTaxPercent\":99,\"ahDurationFee\":0,\"ahClaimTaxPercent\":99,\"ahListingMultiplier\":0,\"items\":{\"GIANT_TOOTH\":{\"market\":\"AUCTION\",\"customPrice\":100000}}}",Settings.class);
        assertEquals(98875,ProfitMath.bazaar(100000,1,config).net());
        assertEquals(988800,ProfitMath.auction(1000000,1,config).net());
        assertEquals("BAZAAR",new Catalog().get("GIANT_TOOTH",config).market());
        String json=JsonFiles.GSON.toJson(config);
        assertFalse(json.contains("bazaarTaxPercent"));assertFalse(json.contains("ahDurationFee"));assertFalse(json.contains("\"market\""));
    }
    @Test void upperBoundaryFollowsRequestedAboveOneHundredMillionRule(){
        var config=new Settings();
        assertEquals(97000000-1200,ProfitMath.auction(100000000,1,config).net());
        assertEquals(100000001*.965-1200,ProfitMath.auction(100000001,1,config).net(),.0001);
        assertEquals(9999999*.98-1200,ProfitMath.auction(9999999,1,config).net(),.0001);
        assertEquals(10000000*.97-1200,ProfitMath.auction(10000000,1,config).net(),.0001);
    }
}
