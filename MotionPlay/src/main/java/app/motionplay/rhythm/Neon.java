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
    boolean raised,wide;
    Neon(MainActivity owner,Skyline scene){
        super(owner);host=owner;world=scene;world.cloak=owner.getPreferences(0).getInt("cloak",0);
    }
    void begin(){
        route=host.exchange.make(host.song,host.duel);
        world.route=route;world.lobby=false;
        mode=1;seen=ready=0;raised=wide=false;
        host.song.player.seekTo(route.start,android.media.MediaPlayer.SEEK_CLOSEST);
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
        float spread=abs(l.getPosition().x-r.getPosition().x)/unit;
        synchronized(route){
            route.advance(mode==2?host.song.player.getCurrentPosition():0);
            if(high>.04f&&!raised){
                if(mode==2)route.act(false);
                raised=true;
            }
            if(high<-.14f)raised=false;
            if(spread>2.32f&&!wide&&!raised){
                if(mode==2)route.act(true);
                wide=true;
            }
            if(spread<1.85f)wide=false;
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
    final String[] tales={"3 попадания подряд лечат","Пары попаданий дают ещё 80 очков","Точный щит даёт ещё 120 очков"};
    int earned;
    int pref(String k){return host.getPreferences(0).getInt(k,0);}
    String record(){return host.duel==null?"full"+host.song.track+host.song.id:host.duel.key();}
    String invite(){return host.exchange.invite(host.exchange.current(0));}
    void wardrobe(){
        String[] names={"Коралл","Бирюза","Янтарь","Северное сияние"};
        int[] cost={0,6,12,0};
        String[] labels=names.clone();
        int owned=pref("owned")|1;
        for(int i=1;i<=2;i++)if((owned&(1<<i))==0)labels[i]+="  •  "+cost[i]+" нот";
        if(pref("map")!=7)labels[3]+="  •  пройди три стиля";
        new android.app.AlertDialog.Builder(host).setTitle("Шарфы  /  "+pref("notes")+" нот").setItems(labels,(d,i)->{
            if(i==3&&pref("map")!=7){host.message("Заверши три встроенных маршрута");return;}
            int price=(owned&(1<<i))==0?cost[i]:0;
            if(pref("notes")<price){host.message("Ноты выдаются за попадания в такт и финиш");return;}
            host.getPreferences(0).edit().putInt("cloak",i).putInt("owned",owned|(1<<i)).putInt("notes",pref("notes")-price).apply();
            world.cloak=i;
        }).show();
    }
    void menu(Canvas c){
        p.setShader(new LinearGradient(0,0,w*.64f,0,0xf805101e,0x00091321,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);p.setShader(null);
        text(c,"M O T I O N P L A Y    /    I",.24f,.105f,.034f,teal);
        text(c,"Долина эха",.24f,.229f,.094f,white);
        text(c,host.song==null?"":Exchange.shortName(host.song.artist)+"   /   "+(host.style==0?"Ambient":host.style==1?"Electro":"Breakbeat"),.24f,.333f,.033f,white);
        panel(c,.24f,.431f,.377f,.093f,0xc1142234);
        text(c,host.loading?"Настройка звука…":"‹     "+host.title+"     ›",.24f,.431f,.039f,gold);
        key(c,.24f,.561f,.377f,"Начать путь",teal);
        key(c,.144f,.702f,.185f,"Камера",0xd01b3144);
        key(c,.338f,.702f,.181f,"Мой трек",0xd01b3144);
        key(c,.24f,.847f,.376f,"Сыграть бурю   •   1:05",0xff365671);
        key(c,.557f,.892f,.174f,"Шарфы",0xd0101d31);
        key(c,.74f,.892f,.172f,"Чат",0xd0101d31);
        key(c,.898f,.892f,.14f,"Вызов",0xd0101d31);
    }
    void complete(){
        mode=4;host.song.player.pause();host.stopCamera();
        earned=route.perfect/3+(route.cleared?3:0);
        int map=pref("map");
        if(route.cleared&&host.chosen==null&&host.duel==null)map|=1<<host.style;
        host.getPreferences(0).edit().putInt(record(),max(pref(record()),route.score))
             .putInt("map",map).putInt("notes",pref("notes")+earned).apply();
    }
    void play(Canvas c,long now){
        boolean visible=!host.camera||now-seen<600;
        if(mode==1){
            if(!visible)ready=0;
            else if(ready==0)ready=now;
            if(ready>0&&now-ready>=3200){
                mode=2;host.song.player.start();
                android.util.Log.i("MotionPlay","Echo playback started "+route.start);
            }
        }
        Route a=route;
        if(mode==2){
            synchronized(a){a.advance(host.song.player.getCurrentPosition());}
            if(a.lives==0||a.cleared){complete();return;}
            if(host.camera&&now-seen>2200){pause();return;}
        }
        panel(c,.5f,.073f,.92f,.093f,0xb40a1221);
        text(c,"‹  Меню",.105f,.07f,.035f,white);
        text(c,"Искры  "+a.lives,.29f,.07f,.035f,gold);
        text(c,"Счёт   "+a.score,.49f,.07f,.04f,white);
        text(c,Challenge.clock(a.time),.68f,.07f,.035f,white);
        text(c,"Ⅱ   Пауза",.87f,.07f,.036f,teal);
        p.setColor(teal);c.drawRect(.054f*w,.12f*h,(.054f+.892f*(a.time-a.start)/(a.duration-a.start))*w,.124f*h,p);
        if(mode==1){
            panel(c,.5f,.414f,.67f,.36f,0xe90a1627);
            text(c,visible?String.valueOf(1+(3199-now+ready)/1000):"Покажи плечи и кисти",.5f,.32f,.068f,teal);
            text(c,new String[]{"Разбуди корни затонувшего леса","Верни голос приливным колоколам","Укрой последний огонь от стражей"}[host.style],.5f,.669f,.037f,gold);
            text(c,host.camera?"Прыжок — подними кисти выше плеч":"Шипы — прыгай. Страж — ставь щит.",.5f,.438f,.041f,white);
            text(c,host.camera?"Щит — разведи руки ниже плеч":"Действуй, когда метка дойдёт до центра",.5f,.525f,.037f,gold);
        }else{
            if(host.song.track==3&&a.time>=72000&&a.time<74000)text(c,"Б У Р Я",.5f,.39f,.045f,white);
            int left=a.until(),color=a.guard()?teal:gold;
            if(host.camera&&!visible)text(c,"Верни руки в кадр",.5f,.31f,.047f,rose);
            else if(left<1200){
                panel(c,.50f,.225f,.286f,.136f,0xde0b1628);
                text(c,(a.guard()?"ЩИТ":"ПРЫЖОК")+(left<=a.window()?" !":""),.5f,.206f,.046f,color);
                panel(c,.5f,.263f,.232f,.005f,white);
                panel(c,.5f,.263f,.034f,.029f,color);
                panel(c,.5f+left*.000094f,.263f,.009f,.041f,white);
            }else if(a.time-a.notice<520)text(c,a.word,.5f,.24f,.062f,a.word.startsWith("−")?rose:gold);
        }
        if(!host.camera){
            key(c,.144f,.887f,.197f,"ЩИТ",teal);
            key(c,.851f,.887f,.212f,"ПРЫЖОК",gold);
        }
    }
    @Override protected void onDraw(Canvas c){
        w=getWidth();h=getHeight();p.setTextAlign(Paint.Align.CENTER);
        if(mode==0)menu(c);
        else if(mode<3)play(c,SystemClock.elapsedRealtime());
        else{
            c.drawColor(0x79040d1f);
            panel(c,.5f,.5f,.64f,.75f,0xf00d192d);
            text(c,mode==3?"Пауза":route.cleared?"Долина звучит":"Искры погасли",.5f,.247f,.074f,teal);
            text(c,route.score+" очков",.5f,.371f,.067f,white);
            text(c,host.duel!=null&&host.duel.points>0?"Друг  "+host.duel.points+"   /   Разница  "+(route.score-host.duel.points):"Точно  "+route.perfect+"   •   Рекорд  "+pref(record())+(mode==4?"   •   Ноты  +"+earned:""),.5f,.48f,.039f,gold);
            key(c,.365f,.619f,.24f,mode==3?"Продолжить":"Ещё раз",teal);
            key(c,.635f,.619f,.24f,"Меню",0xff33435d);
            key(c,.365f,.769f,.24f,mode==4&&host.duel!=null?"Ответить":"Момент",0xff233350);
            key(c,.635f,.769f,.24f,host.exchange.saved()?"♥ Сохранено":"♡ В избранное",0xff233350);
        }
        if(host.active)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if((e.getActionMasked()!=0&&e.getActionMasked()!=MotionEvent.ACTION_POINTER_DOWN)||w==0)return true;
        float x=e.getX(e.getActionIndex())/w,y=e.getY(e.getActionIndex())/h;
        if(mode==0){
            if(host.loading)return true;
            if(y>.81f&&x>.46f){
                if(x<.65f)wardrobe();else if(x<.83f)host.chat.open();else host.share();
            }else if(x>.045f&&x<.44f){
                if(abs(y-.43f)<.057f)host.changeStyle(((host.song==null?0:host.song.track)+(x<.24f?3:1))%4);
                else if(abs(y-.56f)<.067f)host.start(false);
                else if(abs(y-.847f)<.065f)host.load(null,3,new Challenge(3,65000,0,"B"),false);
                else if(abs(y-.70f)<.07f){if(x<.24f)host.start(true);else host.choose();}
            }
        }else if(mode<3){
            if(y<.15f&&x<.19f)host.home();
            else if(y<.15f&&x>.77f)pause();
            else if(mode==2&&!host.camera){
                synchronized(route){route.advance(host.song.player.getCurrentPosition());route.act(x<.5f);}
            }
        }else if(abs(y-.62f)<.068f&&x>.23f&&x<.77f){
            if(x>.5f){host.duel=null;host.home();}
            else if(mode==3){ready=0;mode=1;}
            else host.start(host.camera);
        }else if(abs(y-.77f)<.06f&&!host.loading){
            if(x>.5f)host.exchange.favorite();
            else if(mode==4&&host.duel!=null)host.exchange.text(host.exchange.current(route.score));
            else host.exchange.pick();
        }
        return true;
    }
}