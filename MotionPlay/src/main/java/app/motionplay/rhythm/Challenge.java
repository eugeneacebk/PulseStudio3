package app.motionplay.rhythm;
import java.io.*;
import java.util.*;
import java.util.regex.*;

final class Challenge {
    static final int LIMIT=300000, MAX=48*1024*1024;
    final int track,start,points;
    final String id;
    Challenge(int track,int start,int points,String id){
        if(track<0||track>3||start<0||start>LIMIT-3000||points<0||points>500000||
          !id.matches("B|[0-9a-f]{24}"))throw new IllegalArgumentException();
        this.track=track;this.start=start;this.points=points;this.id=id;
    }
    String key(){return "MP1-"+track+"-"+start+"-"+id;}
    String code(){return key()+"-"+points;}
    static Challenge parse(String text){
        Matcher m=Pattern.compile("MP1-([0-3])-([0-9]{1,6})-(B|[0-9a-f]{24})-([0-9]{1,6})(?![0-9])").matcher(text);
        if(!m.find())throw new IllegalArgumentException();
        return new Challenge(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(4)),m.group(3));
    }
    static String clock(int ms){return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);}
    static void send(OutputStream sink,Challenge c,List<Integer> beats,InputStream audio)throws IOException{
        DataOutputStream d=new DataOutputStream(sink);
        d.writeUTF(c.code());d.writeInt(beats.size());
        for(int t:beats)d.writeInt(t);
        copy(audio,d);d.flush();
    }
    static Challenge read(InputStream source,List<Integer> grid,OutputStream audio)throws IOException{
        DataInputStream d=new DataInputStream(source);
        Challenge c=parse(d.readUTF());
        if(c.id.equals("B"))throw new IOException();
        int n=d.readInt(),prev=-500;
        if(n<1||n>710)throw new IOException();
        for(int i=0;i<n;i++){
            int t=d.readInt();
            if(t<0||t>LIMIT||t-prev<430)throw new IOException();
            grid.add(t);prev=t;
        }
        copy(d,audio);return c;
    }
    static void copy(InputStream src,OutputStream dest)throws IOException{
        byte[] buf=new byte[32768];int total=0;
        for(int n;(n=src.read(buf))!=-1;){
            total+=n;if(total>MAX)throw new IOException("48 MB");
            dest.write(buf,0,n);
        }
        if(total==0)throw new IOException();
    }
}