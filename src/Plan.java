package org.firstlight.sunrise;
import java.time.*;
import java.util.Locale;

final class Plan {
    static boolean matches(String name) {
        if (name == null) return false;
        String normalized = name.toLowerCase(Locale.ROOT).replace(" ", "");
        return normalized.contains("sunset") || normalized.contains("mergbw");
    }

    static ZonedDateTime next(ZonedDateTime now,int wake,int duration){
        ZonedDateTime end=now.toLocalDate().atTime(LocalTime.of(wake/60,wake%60)).atZone(now.getZone());
        while(!end.minusMinutes(duration).isAfter(now)) end=end.plusDays(1);
        return end.minusMinutes(duration);
    }
    static int level(int peak,double fraction){
        return 1+(int)Math.round((peak-1)*fraction*fraction);
    }
    static byte[] packet(int cmd,int value){
        byte[] b={85,(byte)cmd,-1,6,(byte)value,0};
        if(cmd==3) b=new byte[]{85,3,-1,8,(byte)(value>>16),(byte)(value>>8),(byte)value,0};
        int sum=0;
        for(byte v:b) sum+=v&255;
        b[b.length-1]=(byte)((255-sum%255)%255);
        return b;
    }
}
