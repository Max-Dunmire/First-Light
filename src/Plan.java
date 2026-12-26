package org.firstlight.sunrise;

import java.time.*;
import java.util.Locale;

final class Plan {
    static boolean matches(String name) {
        if (name == null) return false;
        String normalized = name.toLowerCase(Locale.ROOT).replace(" ", "");
        return normalized.contains("sunset") || normalized.contains("mergbw");
    }

    static int minutes(int start,int end){return Math.floorMod(end-start,1440);}
    static boolean overlap(int a,int b,int c,int d){
        return minutes(a,c)<minutes(a,b) || minutes(c,a)<minutes(c,d);
    }
    static ZonedDateTime next(ZonedDateTime now,int minute){
        LocalTime time=LocalTime.ofSecondOfDay(minute*60L);
        ZonedDateTime next=now.toLocalDate().atTime(time).atZone(now.getZone());
        return next.isAfter(now)?next:now.toLocalDate().plusDays(1).atTime(time).atZone(now.getZone());
    }
    static int level(int from,int to,long elapsed,long duration){
        if(elapsed>=duration)return to;
        return from+Integer.signum(to-from)*(int)(Math.abs(to-from)*Math.max(0,elapsed)/duration);
    }
    static byte[] packet(int cmd,int value){
        return cmd==3?frame(cmd,value>>16,value>>8,value):frame(cmd,value);
    }
    static byte[] clock(LocalDateTime t){
        return frame(12,t.getYear()>>8,t.getYear(),t.getMonthValue(),t.getDayOfMonth(),
            t.getHour(),t.getMinute(),t.getSecond(),t.getDayOfWeek().getValue());
    }
    static byte[] timer(boolean enabled,int on,int off){
        int flag=enabled?1:0;
        return frame(10,flag,on/60,on%60,127,flag,off/60,off%60,127);
    }
    private static byte[] frame(int command,int... payload){
        byte[] b=new byte[5+payload.length];
        b[0]=85;b[1]=(byte)command;b[2]=-1;b[3]=(byte)b.length;
        for(int i=0;i<payload.length;i++)b[4+i]=(byte)payload[i];
        int sum=0;
        for(byte v:b)sum+=v&255;
        b[b.length-1]=(byte)((255-sum%255)%255);
        return b;
    }
}
