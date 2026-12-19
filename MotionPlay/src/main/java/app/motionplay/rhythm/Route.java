package app.motionplay.rhythm;
import java.util.*;
import static java.lang.Math.*;
final class Route {
    static final int AIR=820;
    int duration; final int style;
    final List<Integer> beats,events=new ArrayList<>();
    final List<Boolean> guards=new ArrayList<>();
    int time,beat,index,score,perfect,combo,lives=4,notice=-2000,jumpAt=-2000,shieldAt=-2000,lastAction=-2000;
    boolean cleared;
    String word="";
    Route(List<Integer> grid,int duration,int style){
        this.duration=duration;this.style=style;
        beats=new ArrayList<>(grid);
        int next=min(3200,duration-950);
        for(int t:grid){
            if(t<next||t>duration-600)continue;
            int k=events.size();
            boolean defend=switch(style){
                case 0 -> k%4==2;
                case 1 -> k%2==1;
                default -> k%4!=0;
            };
            events.add(t);guards.add(defend);
            next=t+new int[]{2000,1620,1320}[style];
        }
        if(events.isEmpty()&&!grid.isEmpty()){
            events.add(grid.get(grid.size()/2));guards.add(false);
        }
    }
    int start,variant;
    static Route section(List<Integer> grid,int duration,int style,int start,int variant,boolean duel){
        Route r=new Route(grid,duration,style);
        r.variant=variant;
        if(variant!=0){
            r.events.clear();r.guards.clear();
            int next=Math.min(3000,duration-900);
            Random rng=new Random(variant);
            for(int t:grid){
                if(t<next||t>duration-600)continue;
                r.events.add(t);
                boolean surge=(t>=72000&&t<94000);
                r.guards.add(surge?r.events.size()%2==0:rng.nextInt(5)<2);
                next=t+(surge?1150:1450+rng.nextInt(650));
            }
        }
        int end=duel?Math.min(duration,start+30000):duration;
        r.start=start;r.time=start;r.duration=end;
        for(int i=r.events.size()-1;i>=0;i--){
            int t=r.events.get(i);
            if(t<start+1250||t>end-470){r.events.remove(i);r.guards.remove(i);}
        }
        while(r.beat<grid.size()&&grid.get(r.beat)<start)r.beat++;
        return r;
    }
    boolean guard(){return index<events.size()&&guards.get(index);}
    int until(){return index>=events.size()?99999:events.get(index)-time;}
    int window(){return 215-25*style;}
    void act(boolean shield){
        if(time-lastAction<275||lives==0)return;
        lastAction=time;
        if(shield)shieldAt=time;
        else if(time-jumpAt>=AIR)jumpAt=time;
    }
    float height(){
        float q=(time-jumpAt)/(float)AIR;
        return q>=1?0:7.6f*q*(1-q);
    }
    float pulse(){
        return beat==0?0:max(0,1-(time-beats.get(beat-1))/330f);
    }
    void advance(int t){
        if(t<time||lives==0)return;
        time=t;
        while(beat<beats.size()&&beats.get(beat)<=time)beat++;
        while(index<events.size()&&until()<=0&&lives>0){
            int dt=(guard()?shieldAt:jumpAt)-events.get(index);
            if(abs(dt)<=window()&&lastAction==(guard()?shieldAt:jumpAt)){
                combo++;boolean great=abs(dt)<=90;
                if(great)perfect++;
                score+=(great?200:100)+min(10,combo)*10;
                word=great?"В РИТМ!":"ЕСТЬ!";
                if(style==0&&combo%3==0&&lives<4){lives++;word="+1 ИСКРА";}
                if(style==1&&combo%2==0){score+=80;word="ДУЭТ +80";}
                if(style==2&&guard()&&great){score+=120;word="ОТРАЖЕНИЕ +120";}
            }else if(until() < -window()){
                lives--;combo=0;word="−1 ИСКРА";
            }else break;
            notice=time;index++;
        }
        cleared=lives>0&&index==events.size()&&time>=duration-50;
    }
}