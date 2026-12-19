package app.motionplay.rhythm;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.ArrayList;
public class RouteTest {
    Route demo(){
        ArrayList<Integer> b=new ArrayList<>();
        for(int i=1000;i<=31500;i+=500)b.add(i);
        return new Route(b,32000);
    }
    @Test public void canFinish(){
        Route r=demo();
        assertTrue(r.jumps.size()>=8);
        for(int t:r.jumps){
            r.advance(t);r.jump();r.advance(t+400);
            assertEquals(2.1f,r.height(),.001f);
        }
        r.advance(r.duration);
        assertEquals(3,r.lives);assertEquals(r.jumps.size(),r.perfect);
    }
    @Test public void missedAndLate(){
        Route r=demo();r.advance(4000);assertEquals(2,r.lives);
        r.advance(32000);assertEquals(0,r.lives);
    }
    @Test public void inputWindow(){
        for(int dt:new int[]{-241,-240,0,150,151}){
            Route r=demo();int j=r.jumps.get(0);
            r.advance(j+dt);r.jump();r.advance(j+600);
            assertEquals(dt>=-240&&dt<=150?3:2,r.lives);
        }
    }
    @Test public void everyCrystalReachable(){
        Route r=demo();
        for(int k=0;k<r.duration;k+=10){
            if(r.item<r.lanes.size())r.lane=r.lanes.get(r.item);
            r.advance(k);if(r.until()==0)r.jump();
        }
        assertEquals(r.jewels.size(),r.taken);
    }
}