package app.motionplay.rhythm;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import static java.lang.Math.*;

final class Song {
    final Chart chart = new Chart();
    final MediaPlayer player = new MediaPlayer();
    boolean detected;
    int duration;
    int style,track;
    String id="B",artist="MotionPlay",name;
    File local;
    void load(Context ctx, Uri uri,int choice) throws Exception {
        track=choice;style=choice==3?0:choice;
        name=MainActivity.NAMES[track];
        int period=new int[]{750,500,400,625}[track];
        if(uri==null){
            File file=new File(ctx.getCacheDir(),"pulse"+track+".wav");
            synth(file,period,track);
            player.setDataSource(file.getPath());
        } else {
            local=new File(uri.getPath());
            id=fingerprint(local);
            player.setDataSource(local.getAbsolutePath());
            MediaMetadataRetriever tags=new MediaMetadataRetriever();
            try{
                tags.setDataSource(local.getAbsolutePath());
                name=tag(tags,MediaMetadataRetriever.METADATA_KEY_TITLE,"Мой трек");
                artist=tag(tags,MediaMetadataRetriever.METADATA_KEY_ARTIST,"Неизвестный артист");
            }finally{tags.release();}
        }
        player.prepare();
        duration=min(Challenge.LIMIT,player.getDuration());
        if(duration<3000)throw new IOException("Короткий трек");
        if(uri==null){
            for(int t=period;t<=duration-400;t+=period) chart.beats.add(t);
            detected=true;
        }else{
            decode(ctx,uri);
            detected=chart.finish(duration);
        }
    }
    static String tag(MediaMetadataRetriever tags,int field,String fallback){
        String s=tags.extractMetadata(field);
        if(s==null||s.trim().isEmpty())return fallback;
        return s.replaceAll("\\p{Cntrl}"," ").substring(0,min(s.length(),48));
    }
    static String fingerprint(File file)throws Exception{
        var digest=java.security.MessageDigest.getInstance("SHA-256");
        try(InputStream s=new FileInputStream(file)){
            byte[] buf=new byte[32768];
            for(int n;(n=s.read(buf))!=-1;)digest.update(buf,0,n);
        }
        byte[] hash=digest.digest();
        StringBuilder key=new StringBuilder();
        for(int i=0;i<12;i++)key.append(String.format(java.util.Locale.ROOT,"%02x",hash[i]&255));
        return key.toString();
    }
    private void decode(Context ctx,Uri uri) throws Exception {
        MediaExtractor ex=new MediaExtractor();
        MediaCodec codec=null;
        try{
            ex.setDataSource(local.getAbsolutePath());
            int i=0;
            while(i<ex.getTrackCount() && !ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/"))i++;
            if(i==ex.getTrackCount())throw new IOException();
            ex.selectTrack(i);
            MediaFormat fmt=ex.getTrackFormat(i);
            codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt,null,null,0);
            codec.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int window=1,n=0;
            double sum=0;
            boolean eos=false, floats=false;
            long deadline=android.os.SystemClock.elapsedRealtime()+60000;
            while(!Thread.currentThread().isInterrupted()){
                if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException();
                if(!eos){
                    int j=codec.dequeueInputBuffer(5000);
                    if(j>=0){
                        long t=ex.getSampleTime();
                        int size=t<0 || t>=duration*1000L ? -1 : ex.readSampleData(codec.getInputBuffer(j),0);
                        eos=size<0;
                        codec.queueInputBuffer(j,0,max(0,size),max(0,t),eos?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                        if(!eos)ex.advance();
                    }
                }
                int k=codec.dequeueOutputBuffer(info,5000);
                if(k==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat out=codec.getOutputFormat();
                    window=out.getInteger(MediaFormat.KEY_SAMPLE_RATE)*out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)/50;
                    floats=out.containsKey(MediaFormat.KEY_PCM_ENCODING)&&out.getInteger(MediaFormat.KEY_PCM_ENCODING)==AudioFormat.ENCODING_PCM_FLOAT;
                }else if(k>=0){
                    ByteBuffer buf=codec.getOutputBuffer(k).order(ByteOrder.nativeOrder());
                    buf.position(info.offset);buf.limit(info.offset+info.size);
                    while(buf.remaining()>=(floats?4:2)){
                        double v=floats?buf.getFloat():buf.getShort()/32768.0;
                        sum+=v*v;
                        if(++n>=window){chart.sample(sum/n);sum=0;n=0;}
                    }
                    codec.releaseOutputBuffer(k,false);
                    if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                }
            }
        }finally{
            if(codec!=null)codec.release();
            ex.release();
        }
    }
    // Three original miniature scores: glass mallets, syncopated keys, broken bass.
    static void synth(File file,int period,int style) throws IOException {
        int rate=24000,count=rate/1000*period*(style==0?192:style==3?224:64);
        ByteBuffer b=ByteBuffer.allocate(44+2*count).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+count*2).putInt(0x45564157).putInt(0x20746d66);
        b.putInt(16).putShort((short)1).putShort((short)1);
        b.putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(count*2);
        double beat=period*.001;
        int[][] melody={{0,7,12,16,14,12,7,4},{0,10,7,3,12,10,14,7},{0,0,7,3,0,10,7,12},{12,7,3,14,10,7,15,12}};
        int[] root={0,-5,3,-2,0,-5,7,-2};
        java.util.Random rand=new java.util.Random(23);
        for(int i=0;i<count;i++){
            int n=i/(period*24);
            double u=(i%(period*24))/(double)rate;
            double f=110*pow(2,root[(n/8)%8]/12.);
            int j=2*n+(u>=beat/2?1:0);
            double v=u%(beat/2);
            double a=2*PI*f*2*pow(2,melody[style][(j+(n/16)*2)%8]/12.)*v;
            double lead=(sin(a)+.32*sin(a*2.01)+.17*sin(a*3.99))*exp(-v*(6+style*3))*min(1,v*400);
            double kick=sin(2*PI*(51*u+3*(1-exp(-38*u))))*exp(-13*u);
            double noise=rand.nextDouble()-.5;
            double drum=noise*(exp(-v*75)*.26+(n%2==1?.7*exp(-u*21):0));
            double bass=sin(PI*f*u)*sin(PI*u/beat);
            if(style==2)bass=tanh(3*bass);
            double pad=(sin(2*PI*f*u)+sin(3*PI*f*u))*sin(PI*u/beat);
            double sample=.49*kick+.23*lead+.19*bass+drum+.10*pad;
            if(style==0||style==3){
                double bar=n%8+u/beat;
                double m=2*PI*f*bar*beat;
                double mist=(sin(m)+.65*sin(m*1.5)+.37*sin(m*2.002))*sin(PI*bar/8);
                double mallet=sin(a)*exp(-v*5)*min(1,v*180);
                double choir=sin(m*2.5+.4*sin(m*.01))*sin(PI*bar/8);
                boolean storm=style==3&&i>=rate*72&&i<rate*94;
                sample=.22*mist+.10*choir+.21*mallet+.31*kick+.10*bass;
                if(style==3)sample+=.16*lead+.11*drum+(storm?.32*kick+.23*drum+.18*lead:0);
                if((n/8)%8>=4)sample+=.08*sin(m*3)*sin(PI*bar/8);
            }
            b.putShort((short)(30000*tanh(sample)*min(1,(count-i)/3000.)));
        }
        try(FileOutputStream s=new FileOutputStream(file)){s.write(b.array());}
    }
}
