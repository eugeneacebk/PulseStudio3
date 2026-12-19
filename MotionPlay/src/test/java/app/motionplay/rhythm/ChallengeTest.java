package app.motionplay.rhythm;
import org.junit.Test;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;
public class ChallengeTest {
    @Test public void sameWorld(){
        Challenge c=Challenge.parse("Вызов MP1-3-65000-B-1000!");
        List<Integer> grid=new ArrayList<>();
        for(int i=625;i<=139375;i+=625)grid.add(i);
        Route full=Route.section(grid,140000,0,0,77,false);
        Route clip=Route.section(grid,140000,0,c.start,77,true);
        assertEquals(95000,clip.duration);
        for(int i=0;i<clip.events.size();i++){
            int t=clip.events.get(i);
            assertEquals(full.guards.get(full.events.indexOf(t)),clip.guards.get(i));
            clip.advance(t);clip.act(clip.guard());clip.advance(t+17);
        }
        clip.advance(95000);assertTrue(clip.cleared);
        assertTrue(clip.perfect>=14);
        assertNotEquals(clip.events,Route.section(grid,140000,0,c.start,0,true).events);
    }
    @Test public void bundle()throws Exception{
        Challenge c=new Challenge(1,4000,620,"1234567890abcdefabcdefab");
        byte[] sound={2,4,8};
        ByteArrayOutputStream data=new ByteArrayOutputStream(),back=new ByteArrayOutputStream();
        List<Integer> grid=Arrays.asList(900,1500,2000),out=new ArrayList<>();
        Challenge.send(data,c,grid,new ByteArrayInputStream(sound));
        Challenge result=Challenge.read(new ByteArrayInputStream(data.toByteArray()),out,back);
        assertEquals(c.code(),result.code());assertEquals(grid,out);assertArrayEquals(sound,back.toByteArray());
    }
    @Test(expected=IllegalArgumentException.class) public void badPosition(){Challenge.parse("MP1-3-999999-B-0");}
    @Test(expected=IOException.class) public void brokenGrid()throws Exception{
        Challenge c=new Challenge(0,0,0,"1234567890abcdefabcdefab");
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        Challenge.send(b,c,Arrays.asList(1234,100),new ByteArrayInputStream(new byte[]{1}));
        Challenge.read(new ByteArrayInputStream(b.toByteArray()),new ArrayList<>(),new ByteArrayOutputStream());
    }
}