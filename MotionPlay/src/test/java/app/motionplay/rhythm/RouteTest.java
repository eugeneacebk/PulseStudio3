package app.motionplay.rhythm;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class RouteTest {
    Route map(int s){
        ArrayList<Integer> b=new ArrayList<>();
        for(int t=500;t<32000;t+=500)b.add(t);
        return new Route(b,32000,s);
    }
    @Test public void allStylesReachFinish(){
        for(int s=0;s<3;s++){
            Route r=map(s);
            assertTrue(r.guards.contains(true)&&r.guards.contains(false));
            for(int t:r.events){
                assertTrue(r.beats.contains(t));
                r.advance(t);r.act(r.guard());r.advance(t+17);
            }
            r.advance(32000);assertTrue(r.cleared);
            assertEquals(r.events.size(),r.perfect);
        }
    }
    @Test public void wrongActionAndSilence(){
        Route r=map(1);r.advance(3500);r.act(true);r.advance(3800);
        assertEquals(3,r.lives);r.advance(32000);assertEquals(0,r.lives);
    }
    @Test public void inclusiveBoundary(){
        for(int d:new int[]{-216,-215,0,215,216}){
            Route r=map(0);int t=r.events.get(0);
            r.advance(t+d);r.act(false);r.advance(t+300);
            assertEquals(Math.abs(d)<=215?4:3,r.lives);
        }
    }
    @Test public void pulseFollowsAudio(){
        Route r=map(1);r.advance(500);assertEquals(1,r.pulse(),.001);
        r.advance(850);assertEquals(0,r.pulse(),.001);
        r.advance(1000);assertEquals(1,r.pulse(),.001);
    }
}