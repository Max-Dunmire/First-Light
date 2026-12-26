package org.firstlight.sunrise;
import java.time.*;
public class Check {
    public static void main(String[] args){
        assert Plan.matches("Sunset lights");
        assert Plan.matches("MeRGBW");
        assert !Plan.matches(null);
        assert !Plan.matches("Speaker");
        ZonedDateTime now=ZonedDateTime.parse("2026-12-26T06:00:00-08:00[America/Los_Angeles]");
        assert Plan.next(now,420).equals(now.plusHours(1));
        assert Plan.next(now.plusHours(1),420).equals(now.plusDays(1).plusHours(1));
        assert Plan.minutes(1430,10)==20;
        assert Plan.overlap(1430,10,5,30);
        assert !Plan.overlap(1430,10,10,40);
        assert Plan.overlap(10,40,10,60);
        for(int a=0;a<=100;a++)for(int b=0;b<=100;b++){
            int prev=a;
            for(int t=0;t<=360;t++){
                int level=Plan.level(a,b,t,360);
                assert a<=b ? level>=prev : level<=prev;
                assert t==360||a==b||level!=b;
                prev=level;
            }
            assert prev==b;
            assert Plan.level(a,b,361,360)==b;
        }
        byte[] timer=Plan.timer(true,420,1320);
        assert timer[1]==10 && timer[3]==13 && timer[4]==1 && timer[5]==7 && timer[7]==127;
        assert timer[8]==1 && timer[9]==22 && timer[11]==127;
        assert Plan.timer(false,0,0)[4]==0 && Plan.timer(false,0,0)[8]==0;
        byte[] clock=Plan.clock(now.toLocalDateTime());
        assert clock[1]==12 && clock[4]==7 && (clock[5]&255)==234 && clock[11]==6;
        byte[] rgb=Plan.packet(3,0xf37b69);
        assert (rgb[4]&255)==243 && rgb[5]==123 && rgb[6]==105;
        for(byte[] b:new byte[][]{timer,clock,rgb}){
            int total=0;for(byte v:b)total+=v&255;
            assert total%255==0;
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
