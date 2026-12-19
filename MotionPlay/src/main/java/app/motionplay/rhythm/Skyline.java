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
    volatile boolean alt;
    volatile int style,cloak;
    int accent,base;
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
        sky=link("attribute vec2 pos; void main(){gl_Position=vec4(pos,0.,1.);}", """
            precision highp float;
            uniform vec2 size;
            uniform float beat, clock, theme, storm, garden;
            float hash(vec2 p){return fract(sin(dot(p,vec2(34.273,67.785)))*3424.543);}
            float noise(vec2 p){
                vec2 i=floor(p),u=fract(p);
                u=u*u*(3.-2.*u);
                return mix(mix(hash(i),hash(i+vec2(1.,0.)),u.x),
                  mix(hash(i+vec2(0.,1.)),hash(i+vec2(1.,1.)),u.x),u.y);
            }
            void main(){
                vec2 uv=gl_FragCoord.xy/size;
                vec2 st=vec2(uv.x*size.x/size.y,uv.y);
                vec2 q=st-vec2(.72*size.x/size.y,.69);
                float r=length(q);
                vec3 top=theme<.5?vec3(.035,.145,.22):theme<1.5?vec3(.10,.09,.275):vec3(.145,.055,.20);
                vec3 mist=theme<.5?vec3(.83,.93,.74):theme<1.5?vec3(.99,.67,.56):vec3(1.,.51,.34);
                vec3 col=mix(mist,top,smoothstep(.32,1.08,uv.y));
                vec2 p=st*vec2(3.1,10.)+vec2(clock*.013,0.);
                float n=.6*noise(p)+.27*noise(p*2.15)+.13*noise(p*5.);
                col+=mist*smoothstep(.46,.93,n)*.22;
                col+=vec3(.94,.77,.45)*exp(-r*7.)*(.72+.1*beat);
                col=mix(col,vec3(1.,.94,.76),1.-smoothstep(.102,.104,r));
                col+=vec3(.68,.53,.27)*(1.-smoothstep(.0005,.002,abs(r-.126-.009*beat)));
                vec2 grid=st*80.;
                if(hash(floor(grid))>.982)col+=vec3(.75)*max(0.,1.-length(fract(grid)-.5)*7.);
                for(int k=0;k<3;k++){
                    float a=float(k);
                    vec2 u=vec2(st.x*(4.+a)+clock*(.014+.019*a),a*5.);
                    float ridge=.32-.085*a+noise(u)*.29+.07*noise(u*3.1)+.024*noise(u*13.);
                    vec3 mountain=mix(top,mist,.56-.17*a+.23*max(0.,ridge-uv.y));
                    col=mix(col,mountain,1.-smoothstep(ridge-.003,ridge,uv.y));
                }
                if(uv.y<.33){
                    float ripple=noise(st*vec2(12.,195.)+clock*.27);
                    col=mix(top,mist,.15+.29*uv.y+.2*ripple);
                    col+=mist*exp(-abs(q.x+.12*(ripple-.5))*13.)*smoothstep(.4,.83,ripple);
                }
                if(garden>.5){
                    col=mix(col,col*vec3(.69,.64,1.15),.75);
                    col=mix(col,vec3(.04,.055,.16)+col*.31,storm);
                    float ribbon=.72+.08*sin(4.*st.x+clock*.45)+.03*sin(st.x*14.+clock*.7);
                    col+=vec3(.08,.38,.48)*exp(-17.*abs(uv.y-ribbon))*(.44+beat*.4);
                    float streak=fract(st.x*84.+st.y*24.);
                    float drop=fract(st.y*5.+clock*2.7+hash(vec2(floor(st.x*84.+st.y*24.),1.)));
                    col+=storm*.28*smoothstep(.935,1.,streak)*smoothstep(.72,1.,drop);
                    float fork=.67+.09*sin(st.y*13.+floor(clock*1.6))+.032*noise(st*40.);
                    col+=storm*vec3(.24,.51,.73)*beat*beat*exp(-190.*abs(uv.x-fork))*smoothstep(.42,.64,uv.y);
                }
                col*=1.-.29*dot(uv-.5,uv-.5);
                gl_FragColor=vec4(col,1.);
            }
            """);
        program=link("""
            uniform mat4 vp;
            attribute vec3 pos;
            attribute vec4 tint;
            varying mediump vec4 v;
            void main(){v=tint;gl_Position=vp*vec4(pos,1.);}
            ""","""
            precision mediump float;
            varying vec4 v;
            uniform float beat;
            void main(){
                vec3 rgb=v.rgb;
                if(v.a>.5)rgb*=.9+.55*beat;
                gl_FragColor=vec4(rgb,1.);
            }
            """);
        glEnableVertexAttribArray(0);
    }
    public void onSurfaceChanged(GL10 gl,int width,int height){
        w=width;h=height;aspect=w/(float)h;
        glViewport(0,0,w,h);
        Matrix.orthoM(projection,0,-5*aspect,5*aspect,-2.35f,7.65f,.1f,65);
        Matrix.setLookAtM(view,0,0,2.4f,30,0,0,0,0,1,0);
        Matrix.multiplyMM(matrix,0,projection,0,view,0);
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

    static float sn(double a){return (float)sin(a);}
    static float cs(double a){return (float)cos(a);}
    void rod(float x,float y,float a,float b,float z,float radius,int c){
        float dx=a-x,dy=b-y,k=radius/(float)sqrt(dx*dx+dy*dy+.0001);
        color(c,1,0);quad(x-dy*k,y+dx*k,z,dx,dy,0,2*dy*k,-2*dx*k,0);
    }
    void stone(float x,float y,float z,float rx,float ry,int c){
        for(int i=0;i<9;i++){
            double a=i*PI*2/9,b=(i+1)*PI*2/9;
            color(c,.83f+.15f*sn(a+.55),0);
            v(x-rx*.17f,y+ry*.16f,z+.26f*rx);
            v(x+rx*cs(a),y+ry*sn(a),z);v(x+rx*cs(b),y+ry*sn(b),z);
        }
    }
    void hoop(float x,float y,float z,float r,float width,int c){
        for(int i=0;i<32;i++){
            double a=i*PI/16,b=(i+1)*PI/16;
            rod(x+cs(a)*r,y+sn(a)*r,x+cs(b)*r,y+sn(b)*r,z,width,c);
        }
    }
    void bough(float x,float y,float z,float len,float angle,int depth,int c,float t){
        float a=x+len*cs(angle),b=y+len*sn(angle);
        rod(x,y,a,b,z,.063f*len,c);
        if(depth>0){
            bough(a,b,z,len*.71f,angle+.51f+.13f*sn(x+t),depth-1,c,t);
            bough(a,b,z,len*.76f,angle-.56f,depth-1,c,t);
        }else{
            stone(a,b,z,.67f*len,.32f*len,c);
            if(sn(a*43)>0)stone(a,b-.13f,z+.2f,.034f,.045f,accent);
        }
    }
    void valley(float travel,float t){
        for(int i=0;i<6;i++){
            float x=(i*8+45-(travel*.25f)%45)%45-22;
            float y=2.5f+sn(i*32)*1.25f;
            int c=style==0?0x356572:style==1?0x514b71:0x623753;
            block(x,-4,-10,1.6f,4+y,1.8f,c);
            block(x,y,-10,2.1f,.26f,2,c);
            hoop(x,y+1.5f,-10,1.24f,.105f,c);
            rod(x,y+.28f,x,y+1.95f,-9,.035f,c);
            stone(x,y+1.65f,-8.5f,.14f,.22f,accent);
            for(int j=0;j<5;j++){
                float sx=x+.36f*j-.75f;
                rod(sx,y,sx+.05f*sn(j+t),y-.8f-.48f*cs(i+j),-8,.02f,c);
            }
        }
        for(int i=0;i<5;i++){
            float x=(i*8+40-(travel*.52f)%40)%40-20;
            bough(x,-1,-5,2.65f+.61f*sn(i*42),1.6f+.28f*cs(i*17),3,base,t*.7f);
            for(int j=0;j<5;j++)stone(x+j*1.52f,-.32f,-4,1.2f,.8f+.44f*cs(i+j),base);
        }
        for(int i=0;i<9;i++){
            float x=(35+i*1.32f+(t*.92f)%35)%35-17,y=5.28f+.47f*sn(i*4+t*.6)+.14f*i;
            for(int d=-1;d<=1;d+=2)rod(x,y,x+d*.19f,y+.08f+.09f*sn(t*5+i),-7,.021f,base);
        }
        for(int i=0;i<80;i++){
            float x=(41+i*7.7f-(travel*.76f)%41)%41-20;
            float y=2.7f+2.6f*sn(i*4.2)+.18f*cs(i+t);
            float a=.013f+.01f*sn(i+t*2)+.011f*light;
            stone(x,y,-2,a,a,accent);
        }
    }
    void ground(float start,float end,float travel,float t){
        start=max(-16,start);end=min(16,end);
        if(end<=start)return;
        float len=end-start,x=(end+start)/2;
        block(x,-3.3f,0,len,3.24f,1.65f,0x101827);
        block(x,-.11f,0,len,.11f,1.7f,base);
        for(int i=(int)ceil((start+travel)*2);i<=(end+travel)*2;i++){
            float a=i*.5f-travel;
            if(a<start+.17f||a>end-.17f)continue;
            stone(a,-.42f,1,.41f,.30f+.10f*cs(i*9),base);
            rod(a,0,a+.13f*sn(t+i),.16f+.095f*cs(i),.86f,.025f,base);
            if(i%5==0){
                float s=.38f+.23f*light;
                rod(a,0,a-.12f,s,-.15f,.019f,accent);
                stone(a-.12f,s,-.1f,.095f,.09f+light*.052f,accent);
            }
        }
    }
    void spirit(float x,float y,float t,boolean air,float shield){
        int scarf=cloak==3?(sn(t*5)>0?ROSE:CYAN):cloak==1?CYAN:cloak==2?GOLD:0xfb624e;
        float stride=air?.78f:sn(t*13);
        int coat=0x202235;
        for(int i=-1;i<=1;i+=2){
            float d=i*stride;
            rod(x,y+.51f,x+.11f+d*.19f,y+.28f+.09f*d,.04f,.077f,coat);
            rod(x+.11f+d*.19f,y+.28f+.09f*d,x-.08f+d*.31f,y+.075f+.19f*max(0,d),.04f,.06f,coat);
        }
        stone(x,y+.73f,.12f,.29f,.42f,coat);
        stone(x+.05f,y+1.23f,.16f,.34f,.33f,0xf5dfbc);
        stone(x+.19f,y+1.22f,.3f,.21f,.21f,0x181a2c);
        stone(x+.29f,y+1.26f,.45f,.045f,.069f,0xffed9b);
        for(int i=0;i<2;i++){
            rod(x-.14f+i*.21f,y+1.43f,x-.39f+i*.27f,y+1.72f+i*.09f,.2f,.055f,0xf5dfbc);
        }
        for(int i=0;i<13;i++){
            float a=x-i*.115f;
            rod(a,y+1+.106f*sn(i*.55+t*6),a-.115f,y+1+.106f*sn((i+1)*.55+t*6),.42f,.085f-i*.004f,scarf);
        }
        rod(x-.05f,y+.89f,x-.04f-.29f*stride,y+.59f,.55f,.079f,0x393650);
        if(shield>0){
            hoop(x,y+.86f,.68f,1.05f+.25f*(1-shield),.052f*shield,CYAN);
            hoop(x,y+.86f,.69f,.92f,.014f,0xeafffb);
        }
    }
    void enemy(float x,float d,float t){
        float attack=max(0,1-abs(d)/.26f);
        float y=1.15f+.13f*sn(t*4)-attack*.24f;
        x+=1.35f;
        for(int s=-1;s<=1;s+=2){
            float a=x+s*.76f,b=y+.46f+.32f*cs(t*7);
            rod(x,y,a,b,.02f,.1f,0x391737);
            for(int i=0;i<4;i++)rod(a+s*i*.115f,b,a+s*(.21f+i*.19f),b-.63f+i*.13f,.04f,.077f,0x271935);
        }
        stone(x,y,.15f,.46f,.56f,0x371331);
        stone(x-.08f,y,.34f,.26f,.26f,0xff4d74);
        stone(x-.13f,y,.45f,.08f,.16f,0xffeeaf);
        if(d>0&&d<1.1f)hoop(x,y,.57f,.51f+d*.61f,.032f,ROSE);
        if(attack>0)rod(x,y,x-attack*2.35f,.86f,.62f,.13f*attack,ROSE);
    }
    public void onDrawFrame(GL10 gl){
        float t=android.os.SystemClock.uptimeMillis()%600000/1000f;
        Route r=route;
        boolean menu=lobby||r==null;
        float time=0,y=0,shield=0;
        light=.38f+.25f*sn(t*4);
        if(!menu)synchronized(r){
            time=r.time;y=r.height();light=r.pulse();shield=max(0,1-(time-r.shieldAt)/500f);
        }
        float speed=style==0?4.7f:style==1?5.8f:6.7f;
        float dist=menu?t*.67f:time*.001f*speed,phase=menu?t:time*.001f;
        float hero=menu?aspect*1.35f:-aspect*2.10f;
        accent=style==0?0x9fffe0:style==1?0xffdc86:0xff9b65;
        base=style==0?0x15404b:style==1?0x292843:0x43203d;
        if(alt){accent=0x94dcff;base=0x282044;}
        glClear(GL_DEPTH_BUFFER_BIT|GL_COLOR_BUFFER_BIT);
        glDisable(GL_DEPTH_TEST);glUseProgram(sky);
        glUniform2f(glGetUniformLocation(sky,"size"),w,h);
        glUniform1f(glGetUniformLocation(sky,"beat"),light);
        glVertexAttribPointer(0,2,GL_FLOAT,false,0,screen);
        glUniform1f(glGetUniformLocation(sky,"clock"),phase);
        glUniform1f(glGetUniformLocation(sky,"theme"),style);
        glUniform1f(glGetUniformLocation(sky,"garden"),alt?1:0);
        glUniform1f(glGetUniformLocation(sky,"storm"),alt&&!menu?max(0,min(1,min(phase-71,95-phase))):0);
        glDrawArrays(GL_TRIANGLES,0,3);
        data.clear();valley(dist,phase);
        if(alt){ // A migration of floating seed pods follows the storm front.
            for(int i=0;i<7;i++){
                float sx=18-((phase*1.45f+i*5.4f)%38),sy=3.63f+sn(phase+i)*.52f+i%3*.55f;
                stone(sx,sy,-2,.34f,.15f,0x443570);
                hoop(sx,sy,-1.7f,.28f+light*.055f,.018f,accent);
                for(int j=0;j<3;j++)rod(sx,sy,sx+.26f*sn(phase+j),sy-.6f-j*.12f,-1.7f,.015f,accent);
            }
        }else if(style==0){
            for(int i=0;i<20;i++){
                float sx=(45+i*7.24f-(dist*.84f)%45)%45-22;
                float sy=.49f+.52f*(1+sn(i*13.4))+min(1,phase/75)*.61f;
                float rad=(.12f+.09f*light)*(.65f+min(1,phase/90));
                rod(sx,0,sx,sy,-2,.024f,base);
                for(int j=0;j<5;j++)stone(sx+rad*cs(j*1.257),sy+rad*sn(j*1.257),-1.6f,rad*.58f,rad*.74f,accent);
                stone(sx,sy,-1.48f,rad*.68f,rad*.68f,GOLD);
            }
        }
        float start=-16;
        if(!menu){
            for(int i=0;i<r.events.size();i++){
                float d=(r.events.get(i)-time)*.001f;
                float x=hero+d*speed;
                if(x<-20)continue;
                if(x>17)break;
                if(r.guards.get(i))enemy(x,d,phase);
                else{
                    float edge=x+speed*.17f;
                    ground(start,edge,dist,phase);
                    start=edge+speed*.34f;
                    float spike=max(0,1-abs(d)/.32f);
                    for(int j=0;j<5;j++){
                        float a=edge+(start-edge)*(j+.5f)/5;
                        color(0xff775a,1,1);
                        v(a-.18f,-1.7f,.06f);v(a,-.42f+spike*.85f,.1f);v(a+.18f,-1.7f,.06f);
                    }
                    glow(edge-.14f,0,0,.26f,.07f,1.6f,GOLD);
                    if(d>0&&d<1.3f)hoop(x,.55f,.7f,.18f+d*.53f,.028f,GOLD);
                }
            }
            float end=hero+(r.duration-time)*.001f*speed;
            if(end<16){hoop(end,1.4f,-.5f,1.45f,.12f,accent);hoop(end,1.4f,-.4f,1.22f,.03f,accent);}
        }
        ground(start,16,dist,phase);
        spirit(hero,y,phase,y>0,shield);
        for(int k=0;k<8;k++){
            float a=(k*4.85f+40-(dist*1.35f)%40)%40-20;
            stone(a,-1.8f,3,2.1f,.68f+.3f*sn(k),0x0c1121);
            for(int j=0;j<9;j++)rod(a,-1.8f,a+sn(j*3.1+k)*1.3f,-1.04f+.6f*sn(j*2.7),3.7f,.068f,0x0c1121);
        }
        glEnable(GL_DEPTH_TEST);glUseProgram(program);
        glUniformMatrix4fv(glGetUniformLocation(program,"vp"),1,false,matrix,0);
        glUniform1f(glGetUniformLocation(program,"beat"),light);
        int count=data.position()/7;
        data.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,28,data);
        data.position(3);glVertexAttribPointer(1,4,GL_FLOAT,false,28,data);
        glEnableVertexAttribArray(1);glDrawArrays(GL_TRIANGLES,0,count);glDisableVertexAttribArray(1);
    }
}
