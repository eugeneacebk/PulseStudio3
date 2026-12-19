package app.motionplay.rhythm;

import org.junit.Test;
import static org.junit.Assert.*;
public class ChartTest {
    @Test public void windows(){
        assertEquals(100,Chart.points(-95));
        assertEquals(50,Chart.points(205));
        assertEquals(0,Chart.points(206));
    }
    @Test public void rhythm(){
        Chart c=new Chart();
        for(int i=0;i<250;i++)c.sample(i%25==0?.5:0);
        assertTrue(c.finish(5000));
        assertEquals(8,c.beats.size());
        assertEquals(1000,(int)c.beats.get(0));
    }
    @Test public void quiet(){
        Chart c=new Chart();
        assertFalse(c.finish(4000));
        assertEquals(5,c.beats.size());
    }
}