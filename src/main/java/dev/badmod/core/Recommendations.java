package dev.badmod.core;
import java.util.*;
/** At most two recommendations; unknown alternatives prevent claiming a best choice. */
public final class Recommendations {
    public record Candidate(int slot,Double firstProfit,Double keyProfit,boolean alreadyNeedsKey) {}
    public record Choice(Integer first,Integer second) {}
    public static Choice choose(List<Candidate> candidates,double minimum) {
        if(candidates.isEmpty()||candidates.stream().anyMatch(c->c.firstProfit()==null))return new Choice(null,null);
        var sorted=candidates.stream().sorted(Comparator.comparingDouble((Candidate c)->c.firstProfit()).reversed()).toList();
        var first=sorted.getFirst();
        if(first.firstProfit()<minimum)return new Choice(null,null);
        if(first.alreadyNeedsKey()||sorted.size()<2)return new Choice(first.slot(),null);
        var second=sorted.stream().skip(1).filter(c->c.keyProfit()!=null).max(Comparator.comparingDouble(c->c.keyProfit())).orElse(null);
        return new Choice(first.slot(),second!=null&&second.keyProfit()>=minimum?second.slot():null);
    }
}
