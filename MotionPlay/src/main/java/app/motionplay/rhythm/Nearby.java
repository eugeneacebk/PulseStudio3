package app.motionplay.rhythm;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.InputFilter;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;

// One secure RFCOMM connection. Both players explicitly select the paired peer.
final class Nearby {
    final MainActivity host;
    static final UUID ID=UUID.fromString("1badcd9e-fdb8-4f75-b844-9fa372ef0dec");
    volatile BluetoothServerSocket listener;
    volatile BluetoothSocket socket;
    volatile DataOutputStream out;
    volatile int generation;
    ExecutorService sender;
    TextView log;
    ScrollView scroll;
    Button send,share,accept;
    int invitation=-1;
    Nearby(MainActivity a){host=a;}
    void open(){
        if(Build.VERSION.SDK_INT>=31&&host.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=PackageManager.PERMISSION_GRANTED){
            host.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},8);return;
        }
        try{
            BluetoothAdapter adapter=host.getSystemService(BluetoothManager.class).getAdapter();
            if(adapter==null||!adapter.isEnabled()){host.message("Включи Bluetooth и сопряги телефоны в настройках");return;}
            List<BluetoothDevice> devices=new ArrayList<>(adapter.getBondedDevices());
            if(devices.isEmpty()){host.message("Сначала сопряги два телефона в настройках Bluetooth");return;}
            String[] labels=new String[devices.size()];
            for(int i=0;i<devices.size();i++)labels[i]=devices.get(i).getName()+"  •  "+devices.get(i).getAddress().substring(12);
            new AlertDialog.Builder(host).setTitle("Чат рядом • выбери телефон").setItems(labels,(d,i)->
                new AlertDialog.Builder(host).setTitle(labels[i]).setMessage("Первый игрок открывает комнату, второй подключается. При выходе история исчезнет.")
                .setPositiveButton("Открыть",(v,b)->room(adapter,devices.get(i),true))
                .setNegativeButton("Войти",(v,b)->room(adapter,devices.get(i),false)).show()).show();
        }catch(Exception e){host.message("Bluetooth недоступен");}
    }
    void close(){
        generation++;
        if(sender!=null)sender.shutdownNow();
        shut(listener);shut(socket);out=null;listener=null;socket=null;
    }
    static void shut(Closeable c){if(c!=null)try{c.close();}catch(IOException ignored){}}
    void line(int id,String s){
        host.runOnUiThread(()->{
            if(id!=generation)return;
            if(log.length()>6000)log.setText("");
            if(s.startsWith("Друг · MotionPlay • Долина эха.")){
                for(int i=0;i<MainActivity.STYLES.length;i++)if(s.contains(MainActivity.STYLES[i])){
                    invitation=i;accept.setEnabled(true);
                }
            }
            log.append(s+"\n");
            scroll.post(()->scroll.fullScroll(android.view.View.FOCUS_DOWN));
            send.setEnabled(out!=null);share.setEnabled(out!=null);
        });
    }
    void write(int id,String value){
        String s=value.trim();
        if(s.isEmpty()||out==null||sender.isShutdown())return;
        sender.execute(()->{
            try{
                DataOutputStream stream=out;
                if(stream==null||id!=generation)return;
                stream.writeUTF(s);stream.flush();line(id,"Я · "+s);
            }catch(IOException e){line(id,"Не отправлено");}
        });
    }
    void room(BluetoothAdapter adapter,BluetoothDevice peer,boolean server){
        close();int id=generation;
        sender=Executors.newSingleThreadExecutor();
        LinearLayout box=new LinearLayout(host);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(34,12,34,10);
        scroll=new ScrollView(host);log=new TextView(host);scroll.addView(log);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,(int)(host.getResources().getDisplayMetrics().heightPixels*.25)));
        EditText field=new EditText(host);field.setSingleLine();field.setHint("Сообщение");
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(240)});
        box.addView(field);
        LinearLayout row=new LinearLayout(host);box.addView(row);
        send=new Button(host);send.setText("Отправить");row.addView(send);
        share=new Button(host);share.setText("Мой стиль");row.addView(share);
        invitation=-1;
        accept=new Button(host);accept.setText("Принять");accept.setEnabled(false);row.addView(accept);
        send.setOnClickListener(v->{write(id,field.getText().toString());field.setText("");});
        share.setOnClickListener(v->write(id,host.neon.invite()));
        AlertDialog dialog=new AlertDialog.Builder(host).setView(box).setNegativeButton("Выйти",null).create();
        accept.setOnClickListener(v->{
            if(invitation>=0){dialog.dismiss();host.changeStyle(invitation);}
        });
        dialog.setOnDismissListener(d->{if(id==generation)close();});dialog.show();
        line(id,server?"Жду второго игрока…":"Подключение…");
        new Thread(()->{
            BluetoothSocket link=null;BluetoothServerSocket wait=null;
            try{
                if(server){
                    wait=adapter.listenUsingRfcommWithServiceRecord("MotionPlay",ID);
                    if(id!=generation)return;
                    listener=wait;link=wait.accept(60000);shut(wait);
                    if(!peer.equals(link.getRemoteDevice()))throw new IOException();
                }else{
                    link=peer.createRfcommSocketToServiceRecord(ID);
                    if(id!=generation)return;
                    socket=link;link.connect();
                }
                if(id!=generation)return;
                socket=link;
                DataInputStream input=new DataInputStream(link.getInputStream());
                out=new DataOutputStream(link.getOutputStream());
                line(id,"Связь установлена");
                while(id==generation){
                    String s=input.readUTF();
                    if(s.length()>240)break;
                    line(id,"Друг · "+s.replace('\n',' '));
                }
            }catch(Exception ignored){
            }finally{
                shut(wait);shut(link);
                if(id==generation){out=null;line(id,"Связь закрыта. Выйди и подключись снова.");}
            }
        },"MotionPlay-room").start();
    }
}