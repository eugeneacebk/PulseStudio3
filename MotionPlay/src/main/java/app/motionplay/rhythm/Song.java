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
    void load(Context ctx, Uri uri) throws Exception {
        if(uri==null){
            File file=new File(ctx.getCacheDir(),"pulse.wav");
            synth(file);
            player.setDataSource(file.getPath());
        } else player.setDataSource(ctx,uri);
        player.prepare();
        duration=min(60000,player.getDuration());
        if(duration<3000)throw new IOException("Короткий трек");
        if(uri==null){
            for(int t=1000;t<=duration-400;t+=500) chart.beats.add(t);
            detected=true;
        }else{
            decode(ctx,uri);
            detected=chart.finish(duration);
        }
    }
    private void decode(Context ctx,Uri uri) throws Exception {
        MediaExtractor ex=new MediaExtractor();
        MediaCodec codec=null;
        try{
            ex.setDataSource(ctx,uri,null);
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
            long deadline=android.os.SystemClock.elapsedRealtime()+30000;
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
    private static void synth(File file) throws IOException {
        int rate=22050,count=rate*32;
        ByteBuffer b=ByteBuffer.allocate(44+2*count).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+count*2).putInt(0x45564157).putInt(0x20746d66);
        b.putInt(16).putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2);
        b.putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(count*2);
        double[] notes={110,164.81,220,329.63,130.81,196,261.63,196,98,146.83,196,293.66,87.31,130.81,174.61,261.63};
        java.util.Random rand=new java.util.Random(17);
        for(int i=0;i<count;i++){
            double t=i/(double)rate,u=t%.5,v=t%.25;
            double f=notes[(int)(t*4)%16];
            double kick=sin(2*PI*(51*u+3*(1-exp(-38*u))))*exp(-12*u);
            double lead=sin(2*PI*f*2*v)*exp(-9*v);
            double hat=(rand.nextDouble()-.5)*exp(-65*v);
            b.putShort((short)(17500*kick+7000*lead+6500*hat));
        }
        try(FileOutputStream s=new FileOutputStream(file)){s.write(b.array());}
    }
}