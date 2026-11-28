package dev.badmod.core;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
class ProfitMathTest {
    @TempDir Path dir;
    @Test void bazaarTaxAppliesToAllProceedsIncludingEssence(){
        var c=new Settings();var result=ProfitMath.bazaar(1000,100,c);
        assertEquals(100000,result.gross());assertEquals(1125,result.fees());assertEquals(98875,result.net());
    }
    @Test void auctionBracketsAndClaimFloor(){
        var c=new Settings();
        assertEquals(990000-1200,ProfitMath.auction(1000000,1,c).net());
        assertEquals(1000000-10000.01-1200,ProfitMath.auction(1000001,1,c).net(),.001);
        assertEquals(9700000-1200,ProfitMath.auction(10000000,1,c).net());
        assertEquals(97000000-1200,ProfitMath.auction(100000000,1,c).net());
    }
    @Test void auctionCostsEachListingAndAllowsWorthlessOverride(){
        var c=new Settings();assertEquals(0,ProfitMath.auction(0,2,c).net());
        assertEquals(ProfitMath.auction(500000,1,c).net()*2,ProfitMath.auction(500000,2,c).net());
    }
    @Test void settingsPersistOverrideAndDistinguished(){
        var c=new Settings();var rule=new Settings.ItemRule();rule.customPrice=1234.0;rule.distinguished=true;rule.mode=Settings.Mode.SELL_OFFER;c.items.put("ESSENCE_WITHER",rule);
        assertDoesNotThrow(()->JsonFiles.write(dir.resolve("settings.json"),c));
        var loaded=assertDoesNotThrow(()->JsonFiles.read(dir.resolve("settings.json"),Settings.class));
        assertEquals(1234.0,loaded.items.get("ESSENCE_WITHER").customPrice);assertTrue(loaded.items.get("ESSENCE_WITHER").distinguished);
        assertEquals(Settings.Mode.SELL_OFFER,loaded.items.get("ESSENCE_WITHER").mode);
    }
    @Test void invalidSettingsAreRejected(){var c=new Settings();c.minimumProfit=Double.NaN;assertThrows(IllegalArgumentException.class,c::validate);}
}
