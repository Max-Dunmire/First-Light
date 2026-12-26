package org.firstlight.sunrise;
import java.time.*;
public class Check {
    public static void main(String[] args){
        assert Plan.matches("Sunset lights");
        assert Plan.matches("MeRGBW");
        assert !Plan.matches(null);
        assert !Plan.matches("Speaker");
        ZonedDateTime now=ZonedDateTime.parse("2026-12-26T06:00:00-08:00[America/Los_Angeles]");
        assert Plan.next(now,450,30).equals(now.plusHours(1));
        assert Plan.next(now.plusHours(1),450,30).equals(now.plusDays(1).plusHours(1));
        assert Plan.next(now,15,30).equals(now.withHour(23).withMinute(45));
        for(int max=2;max<=100;max++){
            int prev=0;
            for(int n=0;n<=240;n++){
                int level=Plan.level(max,n/240.);
                assert level>=prev && level<=max;
                prev=level;
            }
            assert prev==max;
        }
        for(int cmd:new int[]{1,5})for(int i=0;i<=(cmd==1?1:100);i++){
            byte[] packet=Plan.packet(cmd,i);
            assert packet.length==6 && packet[1]==cmd && (packet[4]&255)==i;
            int sum=0;
            for(byte b:packet)sum+=b&255;
            assert sum%255==0;
        }
    }
}
