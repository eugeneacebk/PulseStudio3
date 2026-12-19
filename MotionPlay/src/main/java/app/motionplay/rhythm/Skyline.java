package app.motionplay.rhythm;

import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.*;
import java.util.Random;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;
import static android.opengl.GLES20.*;
import static java.lang.Math.*;

final class Skyline implements GLSurfaceView.Renderer {
    static final int CYAN=0x5effee,ROSE=0xff5398,GOLD=0xffce68,BLUE=0x697cff;
    static final float SPEED=.010f;
    volatile Route route;
    volatile boolean lobby=true;
    int program,sky,w,h;
    final float[] projection=new float[16],view=new float[16],matrix=new float[16];
    final FloatBuffer data=ByteBuffer.allocateDirect(4*7*85000).order(ByteOrder.nativeOrder()).asFloatBuffer();
    final FloatBuffer screen=ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer();
    final Random rng=new Random();
    float aspect,light;
    static int shader(int type,String code){
        int s=glCreateShader(type);
        glShaderSource(s,code);glCompileShader(s);
        int[] ok=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(s));
        return s;
    }
    static int link(String vert,String frag){
        int p=glCreateProgram();
        int a=shader(GL_VERTEX_SHADER,vert),b=shader(GL_FRAGMENT_SHADER,frag);
        glAttachShader(p,a);glAttachShader(p,b);
        glBindAttribLocation(p,0,"pos");glBindAttribLocation(p,1,"tint");
        glLinkProgram(p);glDeleteShader(a);glDeleteShader(b);
        int[] ok=new int[1];glGetProgramiv(p,GL_LINK_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }
    public void onSurfaceCreated(GL10 unused,EGLConfig config){
        screen.position(0);screen.put(new float[]{-1,-1,3,-1,-1,3}).position(0);
        sky=link("attribute vec2 pos;void main(){gl_Position=vec4(pos,0.,1.);}",
            """
            precision mediump float;
            uniform vec2 size;
            uniform float beat;
            void main(){
                vec2 uv=gl_FragCoord.xy/size;
                vec2 q=(uv-vec2(.5,.762))*vec2(size.x/size.y,1.);
                float r=length(q);
                vec3 col=mix(vec3(.96,.32,.49),vec3(.21,.105,.43),smoothstep(.59,.87,uv.y));
                col=mix(col,vec3(.037,.045,.155),smoothstep(.81,1.,uv.y));
                vec2 cell=floor(uv*vec2(210.,110.));
                float star=fract(sin(dot(mod(cell,31.),vec2(12.1,4.7)))*137.83);
                if(star>.973&&uv.y>.8)col+=vec3(.7)*max(0.,1.-length(fract(uv*vec2(210.,110.))-.5)*6.);
                col+=vec3(.65,.23,.09)*exp(-6.*r);
                col+=vec3(.8,.48,.21)*(1.-smoothstep(.001,.004,abs(r-.179-beat*.007)));
                if(r<.148 && (q.y>-.005||fract(q.y*50.)>.17-q.y*2.))
                    col=mix(vec3(1.,.24,.42),vec3(1.,.94,.60),smoothstep(-.14,.11,q.y));
                gl_FragColor=vec4(col,1.);
            }
            """);
        program=link("""
            uniform mat4 vp;
            attribute vec3 pos;
            attribute vec4 tint;
            varying mediump vec4 v;
            varying mediump vec3 point;
            void main(){
                point=pos;v=tint;gl_Position=vp*vec4(pos,1.);
            }
            ""","""
            precision mediump float;
            varying vec4 v;
            varying vec3 point;
            uniform float beat;
            void main(){
                vec3 c=v.rgb;
                if(v.a>1.5){
                    vec2 tile=vec2((point.x+point.z)*1.6,point.y*1.35);
                    vec2 f=fract(tile);
                    float k=fract(sin(dot(mod(floor(tile),17.),vec2(6.7,4.1)))*41.);
                    if(f.x>.21&&f.y>.46&&f.y<.76&&k>.54)
                        c+=mix(vec3(.20,.42,.71),vec3(1.,.46,.25),step(.88,k))*(k-.32);
                }else if(v.a>.5)c*=1.+.45*beat;
                float fog=smoothstep(14.,90.,length(point));
                c=mix(c,vec3(.66,.32,.62),fog*.91);
                gl_FragColor=vec4(c,1.);
            }
            """);
        glEnableVertexAttribArray(0);
    }
    public void onSurfaceChanged(GL10 gl,int width,int height){
        w=width;h=height;aspect=w/(float)h;
        glViewport(0,0,w,h);Matrix.perspectiveM(projection,0,55,aspect,.12f,125);
    }
    float red,green,blue,kind;
    void color(int c,float k,float m){
        red=((c>>16)&255)*k/255;green=((c>>8)&255)*k/255;blue=(c&255)*k/255;kind=m;
    }
    void v(float x,float y,float z){data.put(x).put(y).put(z).put(red).put(green).put(blue).put(kind);}
    void quad(float x,float y,float z,float a,float b,float d,float e,float f,float g){
        v(x,y,z);v(x+a,y+b,z+d);v(x+a+e,y+b+f,z+d+g);
        v(x,y,z);v(x+a+e,y+b+f,z+d+g);v(x+e,y+f,z+g);
    }
    void box(float x,float y,float z,float width,float height,float depth,int c,float mode){
        x-=width/2;z-=depth/2;
        color(c,.84f,mode);quad(x,y,z+depth,width,0,0,0,height,0);
        color(c,.62f,mode);quad(x>0?x:x+width,y,z,0,0,depth,0,height,0);
        color(c,1,mode==2?0:mode);quad(x,y+height,z,width,0,0,0,0,depth);
        if(y>3){color(c,.38f,0);quad(x,y,z,width,0,0,0,0,depth);}
    }
    void block(float x,float y,float z,float a,float b,float d,int c){box(x,y,z,a,b,d,c,0);}
    void glow(float x,float y,float z,float a,float b,float d,int c){box(x,y,z,a,b,d,c,1);}
    void city(float distance,float t){
        for(int side=-1;side<=1;side+=2){
            for(int layer=0;layer<3;layer++){
                float pitch=layer==0?8:11;
                int start=(int)floor((distance-10)/pitch);
                for(int n=start;n<start+12;n++){
                    rng.setSeed(n*135731L+side*4559+layer*428591);
                    float z=distance-n*pitch;
                    float x=side*(8+layer*8+rng.nextFloat()*4);
                    float top=rng.nextFloat()*(layer==0?16:31)-7;
                    float width=3+rng.nextFloat()*4;
                    int c=rng.nextBoolean()?0x252044:0x193459;
                    int sign=rng.nextBoolean()?ROSE:CYAN;
                    box(x,-30,z,width,30+top,pitch-.8f,c,2);
                    block(x,top,z,width*.65f,1.3f,3,0x353663);
                    glow(x,top-.24f,z,width+.06f,.16f,pitch-.74f,sign);
                    if(n%2==0){
                        block(x,top+1,z,.1f,3,.1f,c);glow(x,top+4,z,.23f,.22f,.23f,ROSE);
                    }
                    if(layer==0&&n%3==0){
                        float sx=x-side*width/2;
                        block(sx,top-5,z+3.8f,1.65f,5,.44f,0x291644);
                        for(int k=0;k<6;k++)glow(sx,top-4.55f+k*.72f,z+4.05f,k%2==0?1.26f:.68f,.27f,.10f,sign);
                    }
                }
            }
        }
        for(int k=0;k<8;k++){
            float z=-17-k*7, x=((t*(4+k%3)+k*13)%58-29)*(k%2==0?1:-1);
            float y=4+k%4*1.7f;
            block(x,y,z,1.6f,.37f,.8f,0x252343);
            glow(x,y+.16f,z+.45f,1.3f,.11f,.08f,k%2==0?CYAN:GOLD);
            glow(x+(k%2==0?-2:2),y+.08f,z,2.7f,.04f,.04f,BLUE);
        }
    }
    void roof(float near,float far,boolean edge){
        if(near<-84||far>6)return;
        float back=max(-86,far),front=min(7,near),len=front-back,z=(front+back)/2;
        if(len<=0)return;
        block(0,-1.25f,z,7.3f,1.22f,len,0x242442);
        for(int i=-1;i<=1;i++){
            float x=i*2.15f;
            block(x,-.03f,z,2.1f,.03f,len,0x36365a);
            for(float q=near-1;q>back;q-=2.0f){
                if(q>6)continue;
                block(x,.003f,q,2.10f,.008f,.035f,0x161b38);
                if(i==0)glow(0,.01f,q,.19f,.009f,.08f,0x7686ce);
            }
        }
        for(int s=-1;s<=1;s+=2){
            glow(s*3.39f,0,z,.12f,.09f,len,CYAN);
            glow(s*3.64f,-.5f,z,.08f,.13f,len,ROSE);
            for(float q=near-.7f;q>back;q-=4){
                if(q>5)continue;
                block(s*3.54f,0,q,.24f,.53f,.25f,0x272341);
                glow(s*3.54f,.52f,q,.24f,.12f,.25f,GOLD);
            }
        }
        if(edge&&far>-85){
            glow(0,.015f,far+.17f,7,.06f,.34f,ROSE);
            glow(0,.018f,far+1.5f,6.6f,.06f,.20f,GOLD);
            for(int i=-1;i<=1;i++)for(int s=-1;s<=1;s+=2){
                color(GOLD,1,1);
                quad(i*2.15f,.03f,far+1.85f,s*.65f,0,.62f,0,0,.24f);
            }
        }
    }
    void gem(float x,float y,float z,float t){
        for(int i=0;i<6;i++){
            double a=t+i*PI/3,b=a+PI/3;
            float ax=x+.35f*(float)cos(a),az=z+.35f*(float)sin(a);
            float bx=x+.35f*(float)cos(b),bz=z+.35f*(float)sin(b);
            color(i%2==0?0xfff1a2:GOLD,1,1);v(x,y+.54f,z);v(ax,y,az);v(bx,y,bz);
            color(i%2==0?0xff722c:0xffa146,1,1);v(x,y-.54f,z);v(ax,y,az);v(bx,y,bz);
        }
    }
    void courier(float x,float y,float t,boolean air){
        float stride=air?.85f:(float)sin(16*t);
        int suit=0x343165,ceramic=0xe0eafe;
        if(!air)block(x,.016f,0,.83f,.01f,.70f,0x16132f);
        for(int s=-1;s<=1;s+=2){
            float d=s*stride;
            block(x+s*.17f,y+.29f,-d*.13f,.23f,.31f,.29f,suit);
            float bend=max(0,d)*.15f;
            block(x+s*.17f,y+.085f+bend,-d*.27f,.22f,.28f,.22f,ceramic);
            glow(x+s*.17f,y+.05f+bend,-d*.27f,.245f,.09f,.33f,CYAN);
            block(x+s*.39f,y+.66f,d*.17f,.19f,.34f,.23f,ceramic);
            block(x+s*(air?.58f:.40f),y+(air?.76f:.52f),d*.30f,.21f,.22f,.23f,suit);
            glow(x+s*(air?.58f:.40f),y+(air?.75f:.51f),d*.30f,.23f,.07f,.25f,ROSE);
        }
        block(x,y+.5f,0,.57f,.55f,.39f,suit);
        block(x,y+.79f,0,.64f,.24f,.45f,ceramic);
        glow(x,y+.62f,.24f,.29f,.30f,.09f,CYAN);
        block(x,y+1.07f,-.09f,.65f,.56f,.59f,ceramic);
        block(x,y+1.18f,-.07f,.70f,.24f,.61f,0x171933);
        glow(x,y+1.26f,.25f,.48f,.05f,.04f,CYAN);
        glow(x,y+1.01f,0,.73f,.12f,.54f,ROSE);
        for(int k=0;k<8;k++)
            glow(x-.24f-k*.044f+.07f*(float)sin(t*8-k),y+1.03f-.026f*k+.048f*(float)sin(t*9-k),.29f+.115f*k,.16f,.064f,.14f,ROSE);
    }
    public void onDrawFrame(GL10 gl){
        float t=android.os.SystemClock.uptimeMillis()%600000/1000f;
        Route r=route;
        boolean menu=lobby||r==null;
        float x=0,y=0,dist=t*1.6f,phase=t;
        int ms=0,item=0;
        light=.5f+.5f*(float)sin(t*4);
        if(!menu)synchronized(r){
            ms=r.time;item=r.item;x=r.x;y=r.height();light=r.pulse();dist=ms*SPEED;phase=ms*.001f;
        }
        glClear(GL_DEPTH_BUFFER_BIT|GL_COLOR_BUFFER_BIT);
        glDisable(GL_DEPTH_TEST);glUseProgram(sky);
        glUniform2f(glGetUniformLocation(sky,"size"),w,h);
        glUniform1f(glGetUniformLocation(sky,"beat"),light);
        glVertexAttribPointer(0,2,GL_FLOAT,false,0,screen);
        glDrawArrays(GL_TRIANGLES,0,3);
        float cam=menu?2.75f+(float)sin(t*.4)*.36f:x*.42f;
        Matrix.setLookAtM(view,0,cam,3.8f+y*.22f,6.6f,menu?0:x*.25f,1.03f+y*.16f,-5,0,1,0);
        Matrix.multiplyMM(matrix,0,projection,0,view,0);
        data.clear();
        city(dist,t);
        if(menu){
            roof(8,-16,true);roof(-20,-48,true);roof(-52,-90,false);
            for(int i=0;i<7;i++)gem(2.15f,1,-3-i*2.3f,t*2+i);
        }else{
            float start=dist+8;
            for(int jump:r.jumps){
                float end=dist-(jump+Route.OPEN)*SPEED;
                roof(start,end,true);
                start=dist-(jump+Route.CLOSE)*SPEED;
            }
            roof(start,dist-r.duration*SPEED-90,false);
            for(int i=item;i<r.jewels.size();i++){
                float z=dist-r.jewels.get(i)*SPEED;
                if(z<-72)break;
                gem(r.lanes.get(i)*2.15f,.96f+.11f*(float)sin(t*4+i),z,t*3+i);
            }
            float finish=dist-r.duration*SPEED;
            if(finish>-80){
                for(int s=-1;s<=1;s+=2)glow(s*3.1f,0,finish,.22f,5,.25f,CYAN);
                glow(0,5,finish,6.42f,.25f,.25f,GOLD);
            }
        }
        courier(x,y,phase,y>0);
        glEnable(GL_DEPTH_TEST);glUseProgram(program);
        glUniformMatrix4fv(glGetUniformLocation(program,"vp"),1,false,matrix,0);
        glUniform1f(glGetUniformLocation(program,"beat"),light);
        int count=data.position()/7;
        data.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,28,data);
        data.position(3);glVertexAttribPointer(1,4,GL_FLOAT,false,28,data);
        glEnableVertexAttribArray(1);glDrawArrays(GL_TRIANGLES,0,count);glDisableVertexAttribArray(1);
    }
}
