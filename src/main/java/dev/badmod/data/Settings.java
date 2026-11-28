package dev.badmod.data;
import java.util.*;
public final class Settings {
    public enum Mode { INSTA_SELL, SELL_OFFER }
    public double minimumProfit=100000;
    public boolean overlays=true;
    public boolean distinguishedSound=true;
    public Map<String,ItemRule> items=new TreeMap<>();
    public static final class ItemRule {
        public String name;
        public String floor;
        public Double customPrice;
        public Mode mode; // null defaults to insta-sell
        public boolean distinguished;
    }
    public void validate() {
        if(items==null)throw new IllegalArgumentException("Invalid settings");
        nonnegative(minimumProfit);
        for(var rule:items.values()) {
            if(rule==null)throw new IllegalArgumentException("Invalid item rule");
            if(rule.customPrice!=null)nonnegative(rule.customPrice);
        }
    }
    public static void nonnegative(double n) {
        if(!Double.isFinite(n)||n<0)throw new IllegalArgumentException("Use a finite number of zero or more");
    }
    public static void percent(double n) { nonnegative(n);if(n>100)throw new IllegalArgumentException("Percent must be 0 to 100"); }
}
