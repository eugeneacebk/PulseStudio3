package app.motionplay.rhythm;

import java.util.ArrayList;
import java.util.List;

final class Chart {
    final List<Integer> beats = new ArrayList<>();
    private double mean, previous;
    private int frames;
    void sample(double energy) {
        int ms = frames++ * 20;
        if (ms >= 900 && energy > 0.00004 && energy > mean * 1.65 &&
            energy > previous * 1.32 && (beats.isEmpty() || ms - beats.get(beats.size()-1) >= 430))
            beats.add(ms);
        mean = mean * .90 + energy * .10;
        previous = energy;
    }
    boolean finish(int duration) {
        beats.removeIf(t -> t > duration - 400);
        if (beats.size() >= Math.max(2,duration/3000)) return true;
        beats.clear();
        for(int t=1000;t<=duration-400;t+=600) beats.add(t);
        return false;
    }
    static int lane(int n) { return new int[]{0,2,1,3,2,0,3,1,2,1,0,3}[n%12]; }
    static int points(int delta) {
        int d = Math.abs(delta);
        return d<=95 ? 100 : d<=205 ? 50 : 0;
    }
}