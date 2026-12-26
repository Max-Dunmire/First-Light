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
    static void schedule(Context c){
        SharedPreferences p=prefs(c);
        PendingIntent pi=PendingIntent.getBroadcast(c,1,new Intent(c,Daily.class).setAction("rise"),PendingIntent.FLAG_IMMUTABLE);
        AlarmManager a=c.getSystemService(AlarmManager.class);
        if(!p.getBoolean("daily",false) || !selected(p) || !allowed(c)){ a.cancel(pi); return; }
        long start=Plan.next(ZonedDateTime.now(),p.getInt("wake",450),p.getInt("minutes",30)).toInstant().toEpochMilli();
        a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,start,pi);
    }
    public void onReceive(Context c,Intent i){
        SharedPreferences p=prefs(c);
        schedule(c);
        if("rise".equals(i.getAction()) && selected(p) && p.getBoolean("daily",false)){
            try {
                if(!bluetooth(c)) throw new SecurityException();
                c.startForegroundService(new Intent(c,Lamp.class).setAction("rise"));
            } catch(RuntimeException e){
                p.edit().putString("status","Sunrise blocked • Check Nearby devices and battery settings").apply();
            }
        }
    }
}
