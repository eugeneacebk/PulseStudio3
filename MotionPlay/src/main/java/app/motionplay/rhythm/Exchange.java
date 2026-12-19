package app.motionplay.rhythm;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.io.*;
import static java.lang.Math.*;

final class Exchange {
    final MainActivity h;
    final SharedPreferences prefs;
    Exchange(MainActivity host){
        h=host;prefs=h.getSharedPreferences("discoveries",0);
    }
    static String shortName(String s){return s.length()>19?s.substring(0,18)+"…":s;}
    Route make(Song song,Challenge c){
        int variant=song.id.equals("B")?(song.track==3?77:0):song.id.hashCode()|1;
        return Route.section(song.chart.beats,song.duration,song.style,c==null?0:c.start,variant,c!=null);
    }
    Challenge current(int points){
        Song s=h.song;
        int offset=h.duel!=null?h.duel.start:Math.min(s.duration-3000,Math.max(0,
            h.neon.mode==3||h.neon.mode==4?h.neon.route.time-5000:s.duration>96000?65000:0));
        return new Challenge(s.track,offset,points,s.id);
    }
    String invite(Challenge c){
        return shortName(h.song.artist)+" · "+shortName(h.song.name)+"  "+Challenge.clock(c.start)+
          (c.points>0?"\nМой результат — "+c.points+". Твой ход!":"\nПопробуй пройти этот момент!")+
          "\nMotionPlay → Вызов → Ввести код\n"+c.code();
    }
    void text(Challenge c){
        h.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT,invite(c)),"Отправить другу"));
    }
    void panel(){
        if(h.song==null||h.loading)return;
        Song s=h.song;
        String[] list={"Выбрать момент и сыграть","Ввести код друга","Открыть файл .mpworld",
            saved()?"Убрать из избранного":"В избранное","Моё избранное","Отправить вызов"};
        new AlertDialog.Builder(h).setTitle(shortName(s.name)+" · "+shortName(s.artist))
          .setItems(list,(d,i)->{
            switch(i){
                case 0 -> pick();
                case 1 -> enter();
                case 2 -> h.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),6);
                case 3 -> favorite();
                case 4 -> library();
                case 5 -> send(current(0));
            }
          }).show();
    }
    void pick(){
        Song s=h.song;
        int first=current(0).start/1000;
        SeekBar bar=new SeekBar(h);bar.setMax(max(0,(s.duration-3000)/1000));bar.setProgress(first);
        AlertDialog d=new AlertDialog.Builder(h).setTitle("Момент · "+Challenge.clock(first*1000))
          .setMessage("Начни за несколько секунд до сюрприза. Забег длится до 30 секунд.")
          .setView(bar).setPositiveButton("Играть",(a,b)->{
              Challenge c=new Challenge(s.track,bar.getProgress()*1000,0,s.id);
              if(make(s,c).events.isEmpty()){h.message("Здесь нет препятствий. Выбери момент раньше.");return;}
              h.home();h.duel=c;h.start(false);
          }).setNeutralButton("Отправить",(a,b)->send(new Challenge(s.track,bar.getProgress()*1000,0,s.id)))
          .setNegativeButton("Назад",null).create();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar a,int n,boolean user){d.setTitle("Момент · "+Challenge.clock(n*1000));}
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
        });d.show();
    }
    void enter(){
        EditText field=new EditText(h);field.setHint("MP1-… или сообщение целиком");
        new AlertDialog.Builder(h).setTitle("Вызов друга").setView(field)
            .setPositiveButton("Открыть",(d,i)->{
                try{accept(Challenge.parse(field.getText().toString()));}
                catch(IllegalArgumentException e){h.message("Не вижу кода MP1. Проверь сообщение.");}
            }).setNegativeButton("Назад",null).show();
    }
    File savedFile(String id){return new File(h.getFilesDir(),id+".track");}
    void accept(Challenge c){
        if(h.loading)return;
        if(h.song!=null&&c.id.equals(h.song.id)&&h.song.track==c.track){
            if(c.start>h.song.duration-3000||make(h.song,c).events.isEmpty()){h.message("Неверная отметка");return;}
            h.duel=c;confirm();
        }else if(c.id.equals("B"))h.load(null,c.track,c,false);
        else if(savedFile(c.id).exists())h.load(Uri.fromFile(savedFile(c.id)),c.track,c,false);
        else h.message("Для этого кода нужен тот же файл. Открой .mpworld или выбери исходный трек.");
    }
    void confirm(){
        Challenge c=h.duel;
        new AlertDialog.Builder(h).setTitle(shortName(h.song.name)+" · "+Challenge.clock(c.start))
          .setMessage(shortName(h.song.artist)+"\n"+make(h.song,c).events.size()+" испытаний"+
            (c.points>0?"\nРезультат друга — "+c.points:"")+"\nПосле финиша можно ответить своим счётом.")
          .setPositiveButton("Играть",(d,i)->h.start(false))
          .setNegativeButton("Весь трек",(d,i)->h.duel=null)
          .setNeutralButton("Камера",(d,i)->h.start(true)).setOnCancelListener(d->h.duel=null).show();
    }
    void send(Challenge c){
        if(make(h.song,c).events.isEmpty()){h.message("Выбери более ранний момент");return;}
        if(c.id.equals("B")){text(c);return;}
        new AlertDialog.Builder(h).setTitle("Как отправить?")
          .setMessage("Код сработает у друга с той же записью. Файл .mpworld содержит весь оригинал и его метаданные. Делись им только при наличии права на передачу.")
          .setPositiveButton("Отправить файл",(d,i)->export(c)).setNeutralButton("Только код",(d,i)->text(c))
          .setNegativeButton("Отмена",null).show();
    }
    void export(Challenge c){
        Song song=h.song;h.loading=true;
        h.worker.execute(()->{
            try{
                File dir=new File(h.getCacheDir(),"outgoing");dir.mkdirs();
                File target=new File(dir,c.key()+".mpworld");
                try(var in=new FileInputStream(song.local);var out=new BufferedOutputStream(new FileOutputStream(target))){
                    Challenge.send(out,c,song.chart.beats,in);
                }
                Uri file=androidx.core.content.FileProvider.getUriForFile(h,"app.motionplay.rhythm.world",target);
                h.runOnUiThread(()->{
                    h.loading=false;
                    if(!h.isDestroyed())h.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                        .setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM,file)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Отправить мир"));
                });
            }catch(Exception e){h.runOnUiThread(()->{h.loading=false;h.message("Не удалось создать файл");});}
        });
    }
    String key(){return new Challenge(h.song.track,0,0,h.song.id).code();}
    boolean saved(){return h.song!=null&&prefs.contains(key());}
    void favorite(){
        if(h.loading)return;
        Song s=h.song;String k=key();
        if(saved()){
            prefs.edit().remove(k).apply();
            if(s.local!=null&&!s.local.equals(savedFile(s.id))&&prefs.getAll().keySet().stream().noneMatch(a->a.contains(s.id)))savedFile(s.id).delete();
            h.message("Убрано из избранного");return;
        }
        h.loading=true;
        h.worker.execute(()->{
            try{
                if(s.local!=null&&!s.local.equals(savedFile(s.id))){
                    File temp=File.createTempFile("fav",".tmp",h.getFilesDir());
                    try(var in=new FileInputStream(s.local);var out=new FileOutputStream(temp)){Challenge.copy(in,out);}
                    if(!temp.renameTo(savedFile(s.id)))throw new IOException();
                }
                prefs.edit().putString(k,s.artist+" · "+s.name).apply();
                h.runOnUiThread(()->h.message("В избранном"));
            }catch(Exception e){h.runOnUiThread(()->h.message("Не удалось сохранить трек"));}
            finally{h.runOnUiThread(()->h.loading=false);}
        });
    }
    void library(){
        ArrayList<String> keys=new ArrayList<>(prefs.getAll().keySet());
        if(keys.isEmpty()){h.message("Здесь появятся любимые треки");return;}
        String[] names=new String[keys.size()];
        for(int i=0;i<names.length;i++)names[i]=prefs.getString(keys.get(i),"");
        new AlertDialog.Builder(h).setTitle("Избранное").setItems(names,(d,i)->{
            Challenge c=Challenge.parse(keys.get(i));
            h.load(c.id.equals("B")?null:Uri.fromFile(savedFile(c.id)),c.track);
        }).show();
    }
}