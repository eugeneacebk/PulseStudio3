package app.motionplay.rhythm;
import android.graphics.*;
import android.view.*;
import android.os.SystemClock;
import com.google.mlkit.vision.pose.*;
import static com.google.mlkit.vision.pose.PoseLandmark.*;
import static java.lang.Math.*;

final class Neon extends View {
    final MainActivity host;
    final Skyline world;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Typeface bold=Typeface.create("sans-serif-black",Typeface.NORMAL);
    final Typeface regular=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    final int white=0xfff8f6ff,teal=0xff61ffe2,gold=0xffffd477,rose=0xffff739b,ink=0xff0a0920;
    float w,h;
    int mode; // menu, countdown, running, paused, end
    Route route;
    long ready,seen;
    boolean raised;
    Neon(MainActivity owner,Skyline scene){
        super(owner);host=owner;world=scene;
    }
    void begin(){
        route=new Route(host.song.chart.beats,host.song.duration);
        world.route=route;world.lobby=false;
        mode=1;seen=ready=0;raised=false;
        host.song.player.seekTo(0);
    }
    void pause(){
        if(mode==2||mode==1){host.song.player.pause();mode=3;}
    }
    void pose(Pose body){
        if(mode!=1&&mode!=2)return;
        var a=body.getPoseLandmark(LEFT_SHOULDER);
        var b=body.getPoseLandmark(RIGHT_SHOULDER);
        var l=body.getPoseLandmark(LEFT_WRIST);
        var r=body.getPoseLandmark(RIGHT_WRIST);
        if(a==null||b==null||l==null||r==null||
            min(min(a.getInFrameLikelihood(),b.getInFrameLikelihood()),min(l.getInFrameLikelihood(),r.getInFrameLikelihood()))<.5f)return;
        float unit=abs(a.getPosition().x-b.getPosition().x);
        if(unit<30)return;
        seen=SystemClock.elapsedRealtime();
        float shoulder=(a.getPosition().y+b.getPosition().y)*.5f;
        float high=shoulder-max(l.getPosition().y,r.getPosition().y);
        float dx=(a.getPosition().x+b.getPosition().x-l.getPosition().x-r.getPosition().x)*.5f/unit;
        synchronized(route){
            if(high>.04f&&!raised){
                if(mode==2)route.jump();
                raised=true;
            }
            if(high<-.14f){
                raised=false;
                route.lane=dx<-.32f?-1:dx>.32f?1:0;
            }
        }
    }
    void text(Canvas c,String s,float x,float y,float size,int color){
        p.setColor(color);p.setTextSize(size*h);p.setTypeface(size>.053f?bold:regular);
        p.setShadowLayer(h*.008f,0,h*.004f,0x77000018);
        c.drawText(s,x*w,(y+size*.33f)*h,p);p.clearShadowLayer();
    }
    void panel(Canvas c,float x,float y,float a,float b,int col){
        p.setColor(col);c.drawRoundRect((x-a/2)*w,(y-b/2)*h,(x+a/2)*w,(y+b/2)*h,h*.032f,h*.032f,p);
    }
    void key(Canvas c,float x,float y,float width,String s,int color){
        panel(c,x,y,width,.117f,color);
        text(c,s,x,y,.041f,color==teal||color==gold?ink:white);
    }
    void menu(Canvas c){
        p.setShader(new LinearGradient(0,0,w*.68f,0,0xff0b0a23,0x00090922,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);p.setShader(null);
        panel(c,.238f,.5f,.415f,.914f,0xcb100f29);
        text(c,"M O T I O N P L A Y   /   01",.238f,.125f,.033f,teal);
        text(c,"NEON",.238f,.243f,.137f,white);
        text(c,"КРЫШИ   •   ПЕРВЫЙ СИГНАЛ",.238f,.348f,.032f,rose);
        text(c,host.loading?"Анализ звука…":host.title,.238f,.435f,.036f,white);
        key(c,.238f,.553f,.349f,"Играть  •  касания",teal);
        key(c,.238f,.693f,.349f,"Играть  •  камера",0xff554bab);
        key(c,.155f,.835f,.183f,"Свой трек",0xff302c51);
        key(c,.337f,.835f,.15f,"Демо",0xff302c51);
        key(c,.841f,.875f,.245f,"Классика  2D",0xdd191530);
    }
    void play(Canvas c,long now){
        boolean visible=!host.camera||now-seen<600;
        if(mode==1){
            if(!visible)ready=0;
            else if(ready==0)ready=now;
            if(ready>0&&now-ready>=3200){mode=2;host.song.player.start();android.util.Log.i("MotionPlay","NEON playback started");}
        }
        Route a=route;
        if(mode==2){
            synchronized(a){a.advance(host.song.player.getCurrentPosition());}
            if(a.lives==0||a.time>=a.duration-30||(!host.song.player.isPlaying()&&a.time>a.duration-400)){
                mode=4;host.song.player.pause();host.stopCamera();
                var prefs=host.getPreferences(0);
                if(a.score>prefs.getInt("record",0))prefs.edit().putInt("record",a.score).apply();
                return;
            }
            if(host.camera&&now-seen>2200){pause();return;}
        }
        panel(c,.5f,.073f,.92f,.107f,0xdd110f2b);
        text(c,"‹  Меню",.103f,.07f,.037f,white);
        text(c,"ЗАРЯД  "+a.lives,.256f,.07f,.034f,rose);
        text(c,"◆  "+a.taken,.414f,.07f,.042f,gold);
        text(c,"СЧЁТ   "+a.score,.606f,.07f,.041f,white);
        text(c,"Ⅱ   Пауза",.87f,.07f,.036f,teal);
        p.setColor(teal);c.drawRect(.054f*w,.122f*h,(.054f+.892f*a.time/a.duration)*w,.13f*h,p);
        if(mode==1){
            panel(c,.5f,.445f,.72f,.39f,0xee15122e);
            text(c,visible?String.valueOf(1+(3199-now+ready)/1000):"Покажи плечи и кисти",.5f,.338f,.068f,teal);
            text(c,host.camera?"Подними обе кисти выше плеч для прыжка":"Нажми «Прыжок» на золотой полосе",.5f,.46f,.04f,white);
            text(c,host.camera?"Смести руки в сторону для смены дорожки":"Стрелками собирай кристаллы на соседних крышах",.5f,.551f,.034f,gold);
            text(c,"Восстанови сигнал у ворот города",.5f,.72f,.042f,white);
        }else{
            int left=a.until();
            if(host.camera&&!visible)text(c,"Верни руки в кадр",.5f,.32f,.048f,rose);
            else if(left<1200){
                panel(c,.5f,.228f,.27f,.116f,0xe912102c);
                text(c,left<=205?"ПРЫГАЙ!":"Прыжок через "+((left+99)/100)/10f,.5f,.22f,.042f,left<=205?gold:white);
                panel(c,.5f,.273f,.245f*(1-max(0,left)/1200f),.009f,gold);
            }else if(a.time-a.notice<610)text(c,a.word,.5f,.31f,.066f,a.word.startsWith("−")?rose:gold);
        }
        if(!host.camera){
            key(c,.105f,.869f,.114f,"◀",0xd3292550);
            key(c,.233f,.869f,.114f,"▶",0xd3292550);
            key(c,.843f,.869f,.212f,"ПРЫЖОК",a.until()<=205?gold:teal);
        }
    }
    @Override protected void onDraw(Canvas c){
        w=getWidth();h=getHeight();p.setTextAlign(Paint.Align.CENTER);
        if(mode==0)menu(c);
        else if(mode<3)play(c,SystemClock.elapsedRealtime());
        else{
            c.drawColor(0xa507071d);
            panel(c,.5f,.5f,.65f,.73f,0xf414112d);
            text(c,mode==3?"Пауза":route.lives==0?"Сигнал потерян":"Маяк включён!",.5f,.26f,.075f,teal);
            text(c,route.score+" очков",.5f,.408f,.07f,white);
            text(c,"В такт  "+route.perfect+"   •   Кристаллы  "+route.taken+"   •   Рекорд  "+host.getPreferences(0).getInt("record",0),.5f,.55f,.038f,gold);
            key(c,.365f,.72f,.24f,mode==3?"Продолжить":"Ещё раз",teal);
            key(c,.635f,.72f,.24f,"Меню",0xff514987);
        }
        if(host.active)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if((e.getActionMasked()!=0&&e.getActionMasked()!=MotionEvent.ACTION_POINTER_DOWN)||w==0)return true;
        float x=e.getX(e.getActionIndex())/w,y=e.getY(e.getActionIndex())/h;
        android.util.Log.i("MotionPlay","input "+mode+" @ "+x+","+y+" loading="+host.loading+" song="+(host.song!=null));
        if(mode==0){
            if(host.loading)return true;
            if(x>.7f&&y>.78f){host.classic(true);return true;}
            if(x<.05f||x>.425f)return true;
            if(abs(y-.835f)<.065f){if(x<.25f)host.choose();else host.load(null);}
            else if(abs(y-.553f)<.066f||abs(y-.693f)<.066f)host.start(y>.62f);
        }else if(mode<3){
            if(y<.15f&&x<.19f)host.home();
            else if(y<.15f&&x>.77f)pause();
            else if(mode==2&&!host.camera){
                synchronized(route){
                    if(x>.5f)route.jump();
                    else route.lane=max(-1,min(1,route.lane+(x<.17f?-1:1)));
                }
            }
        }else if(abs(y-.72f)<.08f&&x>.23f&&x<.77f){
            if(x>.5f)host.home();
            else if(mode==3){ready=0;mode=1;}
            else host.start(host.camera);
        }
        return true;
    }
}