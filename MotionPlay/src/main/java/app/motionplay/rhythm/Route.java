package app.motionplay.rhythm;

import java.util.ArrayList;
import java.util.List;

// All positions are derived from playback time. Rendering speed never changes the route.
final class Route {
    static final int AIR=800, OPEN=150, CLOSE=560;
    final int duration;
    final List<Integer> beats;
    final List<Integer> jumps=new ArrayList<>(), jewels=new ArrayList<>(), lanes=new ArrayList<>();
    int time,gate,item,score,lives=3,chain,perfect,taken,launch=-1000,notice=-2000,beat;
    float x;
    int lane;
    String word="";
    Route(List<Integer> source,int length){
        duration=length;
        beats=new ArrayList<>(source);
        int next=length<6000?1500:3500;
        for(int t:beats){
            if(t>=next && t+1000<length){
                jumps.add(t);
                next=t+(t<length/2?2800:2000);
            }
        }
        int last=0;
        for(int t:beats){
            if(t-last<850||t>length-350)continue;
            boolean clear=true;
            for(int j:jumps)if(t>=j-450 && t<j+850){clear=false;break;}
            if(clear){
                jewels.add(t);
                lanes.add(new int[]{0,-1,0,1,1,0,-1,-1}[lanes.size()%8]);
                last=t;
            }
        }
    }
    void jump(){
        if(time-launch>=AIR)launch=time;
    }
    float height(){
        float q=(time-launch)/(float)AIR;
        return q>=1?0:8.4f*q*(1-q);
    }
    int until(){return gate<jumps.size()?jumps.get(gate)-time:99999;}
    void say(String s){word=s;notice=time;}
    void advance(int t){
        if(t<time||lives==0)return;
        float dx=(t-time)*.012f;
        x+=Math.max(-dx,Math.min(dx,lane*2.15f-x));
        time=t;
        while(beat<beats.size()&&beats.get(beat)<=time)beat++;
        while(gate<jumps.size() && time>=jumps.get(gate)+OPEN && lives>0){
            int at=jumps.get(gate++);
            if(launch<=at+OPEN&&launch+AIR>=at+CLOSE){
                chain++;
                boolean exact=Math.abs(launch-at)<=95;
                if(exact)perfect++;
                score+=(exact?200:100)+10*Math.min(chain,10);
                say(exact?"В ТАКТ!":"ПРЫЖОК");
            }else{
                lives--;chain=0;say("−1 ЗАРЯД");
            }
        }
        while(item<jewels.size()&&time>=jewels.get(item)){
            if(Math.abs(x-lanes.get(item)*2.15f)<.94f&&height()<1.25f){
                taken++;score+=50;say("+50");
            }
            item++;
        }
    }
    float pulse(){
        return beat==0?0:Math.max(0,1-(time-beats.get(beat-1))/330f);
    }
}