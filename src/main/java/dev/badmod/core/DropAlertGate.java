package dev.badmod.core;

/** One chime per preview visit, with a short cooldown between screens. */
public final class DropAlertGate {
    private Object screen;
    private boolean played;
    private long lastSound=Long.MIN_VALUE;
    public boolean shouldPlay(Object current,boolean enabled,boolean distinguished,long now) {
        if(current!=screen){screen=current;played=false;}
        if(current==null||!enabled||!distinguished||played)return false;
        if(lastSound!=Long.MIN_VALUE&&now-lastSound<2000)return false;
        played=true;lastSound=now;return true;
    }
    public void reset(){screen=null;played=false;lastSound=Long.MIN_VALUE;}
}
