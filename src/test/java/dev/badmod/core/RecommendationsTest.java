package dev.badmod.core;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class RecommendationsTest {
    @Test void choosesOnlyBestTwoAfterKeyAndThreshold(){
        var result=Recommendations.choose(List.of(new Recommendations.Candidate(10,900000.0,700000.0,false),new Recommendations.Candidate(12,400000.0,200000.0,false),new Recommendations.Candidate(14,350000.0,150000.0,false)),200000);
        assertEquals(10,result.first());assertEquals(12,result.second());
    }
    @Test void avoidsUnprofitableSecondChest(){
        var result=Recommendations.choose(List.of(new Recommendations.Candidate(10,900000.0,700000.0,false),new Recommendations.Candidate(12,250000.0,50000.0,false)),100000);
        assertEquals(10,result.first());assertNull(result.second());
    }
    @Test void afterFirstPurchaseRecommendsOnlyOne(){
        var result=Recommendations.choose(List.of(new Recommendations.Candidate(10,700000.0,700000.0,true),new Recommendations.Candidate(12,200000.0,200000.0,true)),100000);
        assertEquals(10,result.first());assertNull(result.second());
    }
    @Test void unknownPricesDoNotWinByBeingZero(){assertNull(Recommendations.choose(List.of(new Recommendations.Candidate(10,700000.0,600000.0,false),new Recommendations.Candidate(12,null,null,false)),0).first());}
}
