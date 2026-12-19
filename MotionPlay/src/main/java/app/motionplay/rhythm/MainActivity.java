package app.motionplay.rhythm;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.*;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;
import java.util.concurrent.*;

public final class MainActivity extends ComponentActivity {
    android.opengl.GLSurfaceView surface;
    Neon neon;
    Nearby chat;
    static final String[] STYLES={"Туман · эмбиент","Прилив · электро","Пепел · брейкбит"};
    int style;
    Uri chosen;
    void changeStyle(int i){
        if(!loading)load(null,i);
    }
    void share(){
        String s=neon.invite();
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Поделиться открытием"));
    }
    Song song;
    boolean loading,active,camera;
    String title="Neon Run  •  120 BPM";
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    ProcessCameraProvider provider;
    PoseDetector tracker;
    int session;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        chat=new Nearby(this);
        Skyline scene=new Skyline();
        surface=new android.opengl.GLSurfaceView(this);
        surface.setEGLContextClientVersion(2);
        surface.setRenderer(scene);
        neon=new Neon(this,scene);
        android.widget.FrameLayout layout=new android.widget.FrameLayout(this);
        layout.addView(surface);layout.addView(neon);
        setContentView(layout);
        load(null,getPreferences(0).getInt("style",0));
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void load(Uri uri,int choice){
        if(loading)return;
        loading=true;
        worker.execute(()->{
            Song next=new Song();
            try{
                next.load(this,uri,choice);
                runOnUiThread(()->{
                    if(isDestroyed()){next.player.release();return;}
                    if(song!=null)song.player.release();
                    song=next;style=choice;chosen=uri;neon.world.style=style;
                    getPreferences(0).edit().putInt("style",style).apply();
                    title=uri==null?STYLES[style]:next.detected?"Мой трек  •  акценты":"Мой трек  •  ровный ритм";
                    loading=false;
                });
            }catch(Exception e){
                next.player.release();
                runOnUiThread(()->{loading=false;message("Не удалось открыть трек. Выбери другой MP3 длительностью от 3 секунд.");});
            }
        });
    }
    void choose(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,2);
    }
    @Override protected void onActivityResult(int req,int result,Intent i){
        super.onActivityResult(req,result,i);
        if(req==2&&result==RESULT_OK&&i!=null&&i.getData()!=null)load(i.getData(),style);
    }
    void start(boolean motion){
        if(song==null||loading)return;
        if(motion&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CAMERA},7);return;
        }
        camera=motion;
        neon.begin();
        if(motion)openCamera();
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] result){
        super.onRequestPermissionsResult(req,p,result);
        if(req==8){if(result.length>0&&result[0]==0)chat.open();else message("Для чата нужен Bluetooth");return;}
        if(req==7){
            if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)start(true);
            else message("Камера отключена. Доступна игра касаниями.");
        }
    }
    @androidx.camera.core.ExperimentalGetImage
    void openCamera(){
        int ticket=++session;
        var future=ProcessCameraProvider.getInstance(this);
        var ui=androidx.core.content.ContextCompat.getMainExecutor(this);
        future.addListener(()->{
            if(ticket!=session||isDestroyed())return;
            try{
                provider=future.get();
                tracker=PoseDetection.getClient(new PoseDetectorOptions.Builder()
                    .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build());
                ImageAnalysis analysis=new ImageAnalysis.Builder()
                    .setTargetResolution(new android.util.Size(640,480))
                    .setTargetRotation(getWindowManager().getDefaultDisplay().getRotation())
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(ui,proxy->{
                    if(ticket!=session||proxy.getImage()==null){proxy.close();return;}
                    try{
                        int rot=proxy.getImageInfo().getRotationDegrees();
                        InputImage input=InputImage.fromMediaImage(proxy.getImage(),rot);
                        tracker.process(input).addOnSuccessListener(pose->{
                            if(ticket==session){neon.pose(pose);}
                        }).addOnFailureListener(err->{if(ticket==session)failCamera();})
                          .addOnCompleteListener(t->proxy.close());
                    }catch(Exception e){proxy.close();failCamera();}
                });
                provider.bindToLifecycle(this,CameraSelector.DEFAULT_FRONT_CAMERA,analysis);
            }catch(Exception e){failCamera();}
        },ui);
    }
    void failCamera(){home();message("Камера недоступна. Закрой другие приложения с камерой или играй касаниями.");}
    void stopCamera(){
        session++;
        if(provider!=null)provider.unbindAll();
        if(tracker!=null){tracker.close();tracker=null;}
    }
    void home(){
        stopCamera();
        if(song!=null){song.player.pause();song.player.seekTo(0);}
        neon.mode=0;neon.world.lobby=true;
    }
    @Override public void onBackPressed(){if(neon.mode!=0)home();else super.onBackPressed();}
    @Override protected void onPause(){
        active=false;neon.pause();surface.onPause();
        
        super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();active=true;surface.onResume();neon.invalidate();
        getWindow().getDecorView().setSystemUiVisibility(5894);
        
    }
    @Override protected void onDestroy(){
        chat.close();stopCamera();worker.shutdownNow();
        if(song!=null)song.player.release();
        super.onDestroy();
    }
}