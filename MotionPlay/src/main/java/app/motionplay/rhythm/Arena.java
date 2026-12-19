package app.motionplay.rhythm;

import android.graphics.*;
import android.view.*;
import android.os.SystemClock;
import com.google.mlkit.vision.pose.*;
import static java.lang.Math.*;
import static com.google.mlkit.vision.pose.PoseLandmark.*;

final class Arena extends View {
    final MainActivity host;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int mint=0xff4df4ce,pink=0xffff7598,white=0xfff4f6ff,grey=0xffafb5da,ink=0xff0a0c20;
    final float[] px={-1,-1},py={0,0};
    final int[] hand={-1,-1};
    int state,score,combo,best,hits,index,flash;
    long seen,ready,feedback;
    String result="";
    float w,h;
    Arena(MainActivity owner){
        super(owner);host=owner;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    }
    long now(){return SystemClock.elapsedRealtime();}
    void prepare(){
        score=combo=hits=index=best=0;
        feedback=seen=ready=0;
        hand[0]=hand[1]=-1;
        host.song.player.seekTo(0);
        state=1;
    }
    void pause(){host.song.player.pause();state=3;}
    boolean valid(PoseLandmark l){return l!=null&&l.getInFrameLikelihood()>.55f;}
    // Map wrists relative to shoulders so the game works seated and standing.
    void updatePose(Pose body){
        PoseLandmark a=body.getPoseLandmark(LEFT_SHOULDER),b=body.getPoseLandmark(RIGHT_SHOULDER);
        if(!valid(a)||!valid(b))return;
        float unit=abs(a.getPosition().x-b.getPosition().x);
        if(unit<30)return;
        float mx=(a.getPosition().x+b.getPosition().x)*.5f;
        float my=(a.getPosition().y+b.getPosition().y)*.5f;
        for(int i=0;i<2;i++){
            PoseLandmark wrist=body.getPoseLandmark(i==0?LEFT_WRIST:RIGHT_WRIST);
            if(!valid(wrist)){hand[i]=-1;px[i]=-1;continue;}
            seen=now();
            float dx=(mx-wrist.getPosition().x)/unit;
            float dy=(wrist.getPosition().y-my)/unit;
            px[i]=max(.04f,min(.96f,.5f+dx*.27f));
            py[i]=max(.16f,min(.94f,.52f+dy*.34f));
            int zone=abs(dx)<.32f||abs(dy)<.12f?-1:(dx<0?0:2)+(dy>0?1:0);
            if(state==2&&zone>=0&&zone!=hand[i])hit(zone);
            hand[i]=zone;
        }
    }
    void hit(int lane){
        var beats=host.song.chart.beats;
        if(index>=beats.size()||lane!=Chart.lane(index))return;
        int d=host.song.player.getCurrentPosition()-beats.get(index);
        int value=Chart.points(d);
        if(value==0)return;
        score+=value;hits++;combo++;best=max(combo,best);index++;
        flash=lane;feedback=now();result=value==100?"ТОЧНО +100":"ЕСТЬ +50";
    }
    void label(Canvas c,String s,float x,float y,float size,int color){
        p.setColor(color);p.setTextSize(size*h);
        c.drawText(s,x*w,(y+size*.34f)*h,p);
    }
    void button(Canvas c,float x,float y,String s,int color){
        p.setColor(color);c.drawRoundRect((x-.148f)*w,(y-.063f)*h,(x+.148f)*w,(y+.063f)*h,.035f*h,.035f*h,p);
        label(c,s,x,y,.045f,color==mint?ink:white);
    }
    void ring(Canvas c,float x,float y,float r,int color,float width){
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width*h);
        c.drawCircle(x*w,y*h,r*h,p);p.setStyle(Paint.Style.FILL);
    }
    float x(int i){return i<2?.205f:.795f;}
    float y(int i){return i%2==0?.32f:.75f;}
    void drawGame(Canvas c){
        Song song=host.song;
        long tm=now();
        boolean visible=!host.camera||tm-seen<380;
        if(state==1){
            if(!visible)ready=0;
            else if(ready==0)ready=tm;
            if(ready>0&&tm-ready>=3000){state=2;song.player.start();}
        }
        int time=song.player.getCurrentPosition();
        var beats=song.chart.beats;
        if(state==2){
            while(index<beats.size()&&time>beats.get(index)+205){
                index++;combo=0;feedback=tm;result="МИМО";flash=-1;
            }
            if(time>=song.duration-25||(!song.player.isPlaying()&&time>song.duration-300)){
                song.player.pause();state=4;host.stopCamera();return;
            }
            if(host.camera&&tm-seen>2200){pause();return;}
        }
        p.setColor(mint);c.drawRect(0,0,w*time/song.duration,h*.009f,p);
        label(c,"‹  МЕНЮ",.10f,.076f,.04f,grey);
        label(c,"ПАУЗА",.90f,.076f,.04f,grey);
        for(int i=0;i<4;i++){
            int col=i<2?mint:pink;
            boolean selected=host.camera&&visible&&(hand[0]==i||hand[1]==i);
            p.setColor(selected?0x554dffff:0x242f4871);
            c.drawCircle(w*x(i),h*y(i),.123f*h,p);
            ring(c,x(i),y(i),.123f,0x77536489,.006f);
            label(c,i%2==0?"↑":"↓",x(i),y(i),.08f,selected?white:grey);
            if(tm-feedback<300&&flash==i)ring(c,x(i),y(i),.125f+(tm-feedback)*.00019f,white,.01f);
        }
        if(state==2){
            for(int j=index;j<beats.size()&&beats.get(j)-time<850;j++){
                float gap=max(0,beats.get(j)-time)/850f;
                int lane=Chart.lane(j),col=lane<2?mint:pink;
                ring(c,x(lane),y(lane),.123f+gap*.105f,col,j==index?.014f:.004f);
                if(j==index)ring(c,x(lane),y(lane),.123f,col,.006f);
            }
            label(c,"СЧЁТ",.5f,.19f,.037f,grey);
            label(c,""+score,.5f,.325f,.115f,white);
            label(c,"× "+combo,.5f,.51f,.078f,mint);
            if(tm-feedback<380)label(c,result,.5f,.67f,.047f,flash<0?pink:white);
            if(!visible)label(c,"Вернись в кадр",.5f,.83f,.045f,pink);
        }else{
            label(c,visible?""+(3-(tm-ready)/1000):"Встань в кадр",.5f,.43f,visible?.17f:.059f,white);
            label(c,host.camera?"Плечи и кисти должны быть видны":"Коснись цели при совпадении колец",.5f,.61f,.033f,grey);
        }
        if(host.camera&&visible)for(int i=0;i<2;i++)if(px[i]>=0){
            p.setColor(white);c.drawCircle(px[i]*w,py[i]*h,h*.025f,p);
            ring(c,px[i],py[i],.036f,mint,.005f);
        }
        label(c,host.camera?"Веди руку в подсвеченную зону в такт":"Касайся цели в такт",.5f,.945f,.035f,grey);
    }
    @Override protected void onDraw(Canvas c){
        w=getWidth();h=getHeight();
        c.drawColor(ink);
        long tm=now();
        for(int i=0;i<52;i++){
            float amp=(float)(.11+.08*sin(i*.36+tm*.002)+.025*cos(i*.77-tm*.004));
            p.setColor(i<26?0x184df4ce:0x18ff7598);
            float left=w*(i+.22f)/52;
            c.drawRoundRect(left,h*(.50f-amp),left+w*.009f,h*(.50f+amp),8,8,p);
        }
        if(state==0){
            label(c,"‹   Вернуться в NEON 3D",.5f,.105f,.034f,mint);
            label(c,"MotionPlay",.5f,.275f,.147f,white);
            label(c,host.loading?"Анализ музыки…":host.title,.5f,.43f,.049f,grey);
            button(c,.335f,.59f,"Играть руками",mint);
            button(c,.665f,.59f,"Касания",0xff484593);
            button(c,.335f,.76f,"Свой трек",0xff242744);
            button(c,.665f,.76f,"Демо",0xff242744);
            label(c,"Один игрок   /   Раунд до 60 секунд   /   Без записи видео",.5f,.92f,.036f,grey);
        }else if(state==1||state==2)drawGame(c);
        else{
            label(c,state==3?"Пауза":"Раунд завершён",.5f,.19f,.078f,mint);
            label(c,score+" очков",.5f,.365f,.105f,white);
            label(c,"Попадания  "+hits+" / "+host.song.chart.beats.size()+"     •     Лучшая серия  "+best,.5f,.53f,.047f,grey);
            button(c,.335f,.73f,state==3?"Продолжить":"Ещё раз",mint);
            button(c,.665f,.73f,"Меню",0xff343654);
        }
        if(host.active)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()!=MotionEvent.ACTION_DOWN||w==0)return true;
        float x=e.getX()/w,y=e.getY()/h;
        boolean left=x<.5f;
        if(state==0){
            if(y<.19f){host.classic(false);return true;}
            if(host.loading||abs(abs(x-.5f)-.165f)>.15f)return true;
            if(abs(y-.59f)<.07f)host.start(left);
            else if(abs(y-.76f)<.07f){if(left)host.choose();else host.load(null);}
        }else if(state==1||state==2){
            if(y<.145f&&x<.2f)host.home();
            else if(y<.145f&&x>.8f&&state==2)pause();
            else if(state==2&&!host.camera){
                for(int i=0;i<4;i++)if(hypot((x-x(i))*w/h,y-y(i))<.17)hit(i);
            }
        }else if(abs(y-.73f)<.08f&&abs(abs(x-.5f)-.165f)<.155f){
            if(!left)host.home();
            else if(state==3){state=1;ready=0;}
            else host.start(host.camera);
        }
        return true;
    }
}