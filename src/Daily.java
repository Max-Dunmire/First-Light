package org.firstlight.sunrise;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;

public class Daily extends BroadcastReceiver {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("light",0);}
    static boolean allowed(Context c){
        return Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }
    static boolean bluetooth(Context c){
        return Build.VERSION.SDK_INT<31 || c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0;
    }
    static boolean selected(SharedPreferences p){
        return android.bluetooth.BluetoothAdapter.checkBluetoothAddress(p.getString("address",null));
    }
    static boolean enabled(SharedPreferences p,String name){
        return p.getBoolean(name+"Enabled", false);
    }
    static boolean conflict(SharedPreferences p){
        return Plan.overlap(p.getInt("riseStart",420),p.getInt("riseEnd",450),
            p.getInt("setStart",1290),p.getInt("setEnd",1320));
    }
    static void schedule(Context c){
        SharedPreferences p=prefs(c);
        if(!p.contains("riseStart")){
            int end=p.getInt("wake",450);
            p.edit().putInt("riseStart",Math.floorMod(end-p.getInt("minutes",30),1440))
                .putInt("riseEnd",end).putInt("riseTo",p.getInt("peak",100))
                .putBoolean("riseEnabled",p.getBoolean("daily",false))
                .putInt("riseColor",p.getInt("color",0)).apply();
        }
        AlarmManager a=c.getSystemService(AlarmManager.class);
        for(String name:new String[]{"rise","set"}){
            PendingIntent pi=PendingIntent.getBroadcast(c,1,new Intent(c,Daily.class).setAction(name),PendingIntent.FLAG_IMMUTABLE);
            if(!enabled(p,name)||!selected(p)||!allowed(c)){a.cancel(pi);continue;}
            ZonedDateTime start=Plan.next(ZonedDateTime.now(),p.getInt(name+"Start",1290));
            a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,start.toInstant().toEpochMilli(),pi);
        }
    }
    public void onReceive(Context c,Intent i){
        SharedPreferences p=prefs(c);
        schedule(c);
        String name=i.getAction();
        if(("rise".equals(name)||"set".equals(name))&&selected(p)&&enabled(p,name)){
            try{
                if(!bluetooth(c))throw new SecurityException();
                c.startForegroundService(new Intent(c,Lamp.class).setAction(name));
            }catch(RuntimeException e){
                p.edit().putString("status","Check Nearby devices and battery settings").apply();
            }
        }
    }
}
