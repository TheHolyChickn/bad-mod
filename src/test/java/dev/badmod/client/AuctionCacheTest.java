package dev.badmod.client;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class AuctionCacheTest {
    @TempDir Path folder;
    @Test void freshQuotesSurviveRestartWithoutRenewingTheirTimestamp() throws Exception {
        var path=folder.resolve("prices.json");long time=System.currentTimeMillis()-10000;
        var prices=new Prices(new Catalog(),Settings::new,path);
        prices.auctions=Map.of("GIANTS_SWORD",new Prices.Quote(Double.NaN,Double.NaN,100000000,time));prices.saveCache();
        var restored=new Prices(new Catalog(),Settings::new,path);restored.loadCache();
        assertEquals(100000000,restored.auctions.get("GIANTS_SWORD").lowestBin());assertEquals(time,restored.auctions.get("GIANTS_SWORD").updated());
        assertFalse(Files.readString(path).contains("NaN"));
    }
    @Test void staleUnrelatedAndCorruptCachedPricesAreIgnored() throws Exception {
        var path=folder.resolve("prices.json");var prices=new Prices(new Catalog(),Settings::new,path);
        prices.auctions=Map.of("GIANTS_SWORD",new Prices.Quote(0,0,1,1),"UNRELATED",new Prices.Quote(0,0,1,System.currentTimeMillis()));prices.saveCache();
        var restored=new Prices(new Catalog(),Settings::new,path);restored.loadCache();assertTrue(restored.auctions.isEmpty());
        Files.writeString(path,"broken");assertDoesNotThrow(restored::loadCache);assertTrue(restored.auctions.isEmpty());
    }
}
