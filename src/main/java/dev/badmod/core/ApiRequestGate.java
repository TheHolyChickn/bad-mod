package dev.badmod.core;
/** Limits authenticated profile calls; callers persist nextAllowed before issuing a request. */
public final class ApiRequestGate {
    public static final long INTERVAL=300_000;
    private long nextAllowed;
    private boolean busy;
    public ApiRequestGate(long nextAllowed){this.nextAllowed=nextAllowed;}
    public synchronized boolean begin(long now){if(busy||now<nextAllowed)return false;busy=true;nextAllowed=now+INTERVAL;return true;}
    public synchronized void complete(){busy=false;}
    public synchronized void backoff(long now,long delay){nextAllowed=Math.max(nextAllowed,now+delay);}
    public synchronized long nextAllowed(){return nextAllowed;}
}
