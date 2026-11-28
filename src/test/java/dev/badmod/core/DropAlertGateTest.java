package dev.badmod.core;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DropAlertGateTest {
    @Test void repeatedTicksOnlyChimeOncePerPreview(){
        var gate=new DropAlertGate();var screen=new Object();
        assertFalse(gate.shouldPlay(screen,true,false,100));
        assertTrue(gate.shouldPlay(screen,true,true,500));
        assertFalse(gate.shouldPlay(screen,true,true,5000));
    }
    @Test void transitionsRespectCooldownAndMute(){
        var gate=new DropAlertGate();var first=new Object();var second=new Object();
        assertFalse(gate.shouldPlay(first,false,true,0));
        assertTrue(gate.shouldPlay(first,true,true,100));
        assertFalse(gate.shouldPlay(second,true,true,1000));
        assertTrue(gate.shouldPlay(second,true,true,2100));
        gate.reset();assertTrue(gate.shouldPlay(first,true,true,2200));
    }
}
