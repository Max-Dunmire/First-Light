package org.firstlight.sunrise;

import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class Lamp extends Service {
    String address;
    static final UUID SERVICE=UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb");
    static final UUID WRITE=UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb");
    final Handler h=new Handler(Looper.getMainLooper());
    final Queue<byte[]> queue=new ArrayDeque<>();
    BluetoothGatt g;
    ScanCallback scan;
    BluetoothLeScanner scanner;
    void stopScan(){
        if(scan!=null){
            try{scanner.stopScan(scan);}catch(IllegalStateException|SecurityException ignored){}
            scan=null;
        }
    }
    void open(BluetoothDevice device){
        stopScan();
        h.removeCallbacks(timeout);
        g=device.connectGatt(this,false,callbacks,BluetoothDevice.TRANSPORT_LE);
        h.postDelayed(timeout,14000);
    }
    BluetoothGattCharacteristic ch;
    PowerManager.WakeLock lock;
    SharedPreferences prefs;
    String mode;
    int peak,level,attempts,color;
    long duration,start;
    boolean ramp;
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        prefs=Daily.prefs(this);
        lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"FirstLight:lamp");
        lock.setReferenceCounted(false);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("lamp","Lamp control",NotificationManager.IMPORTANCE_LOW));
    }
    void status(String text){
        prefs.edit().putString("status",LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))+"   "+text).apply();
    }
    public int onStartCommand(Intent i,int flags,int id){
        reset();
        mode=i.getAction();
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Lamp.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"lamp").setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("First Light").setContentText("rise".equals(mode)?"Morning sunrise in progress":"Connecting to lamp")
            .setContentIntent(open).addAction(0,"Stop",stop).setOngoing(true).build());
        if("stop".equals(mode)){finish("Stopped at current level");return START_NOT_STICKY;}
        address="probe".equals(mode)?i.getStringExtra("candidate"):prefs.getString("address",null);
        if(!BluetoothAdapter.checkBluetoothAddress(address) ||
            ("rise".equals(mode)&&!prefs.getBoolean("daily",false))){
            finish("Choose a lamp first");return START_NOT_STICKY;
        }
        ramp="rise".equals(mode)||"preview".equals(mode);
        peak="preview".equals(mode)?25:prefs.getInt(ramp?"peak":"manual",ramp?100:40);
        duration="preview".equals(mode)?60000L:prefs.getInt("minutes",30)*60000L;
        color=prefs.getInt("color",0);
        start=0;
        attempts=0;
        lock.acquire((ramp?duration:0)+120000);
        connect();
        return START_NOT_STICKY;
    }
    void reset(){
        h.removeCallbacksAndMessages(null);
        stopScan();
        queue.clear();
        BluetoothGatt old=g;
        g=null;
        if(old!=null)try{old.close();}catch(SecurityException ignored){}
        if(lock.isHeld()) lock.release();
    }
    void finish(String message){
        reset();
        status(message);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    public void onDestroy(){reset();super.onDestroy();}
    void connect(){
        attempts++;
        status(attempts==1?"Connecting…":"Reconnecting…");
        try{
            BluetoothAdapter adapter=getSystemService(BluetoothManager.class).getAdapter();
            if(adapter==null||!adapter.isEnabled()){finish("Turn on Bluetooth and try again");return;}
            // A scan gives Android the advertised LE address type on a fresh phone.
            if(Build.VERSION.SDK_INT>=31 && checkSelfPermission("android.permission.BLUETOOTH_SCAN")==0
                && attempts!=2 && (scanner=adapter.getBluetoothLeScanner())!=null){
                scan=new ScanCallback(){
                    public void onScanResult(int type,ScanResult result){
                        h.post(()->{if(scan==this)open(result.getDevice());});
                    }
                    public void onScanFailed(int code){h.post(()->{if(scan==this)retry();});}
                };
                scanner.startScan(Collections.singletonList(new ScanFilter.Builder().setDeviceAddress(address).build()),
                    new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scan);
                h.postDelayed(timeout,7500);
            } else open(adapter.getRemoteDevice(address));
        }catch(SecurityException e){finish("Allow Nearby devices in Settings");}
    }
    final Runnable timeout=()->retry();
    void retry(){
        reset();
        if(attempts>=3){finish("Connection failed • Check lamp power and close MeRGBW");return;}
        lock.acquire((ramp?duration:0)+120000);
        status("Link lost • Retrying…");
        h.postDelayed(this::connect,1600);
    }
    final BluetoothGattCallback callbacks=new BluetoothGattCallback(){
        public void onConnectionStateChange(BluetoothGatt link,int code,int state){
            h.post(()->{
                if(link!=g)return;
                if(code!=0||state==BluetoothProfile.STATE_DISCONNECTED){retry();return;}
                if(state==BluetoothProfile.STATE_CONNECTED&&!g.discoverServices()) retry();
            });
        }
        public void onServicesDiscovered(BluetoothGatt link,int code){
            h.post(()->{
                if(link!=g)return;
                if(code!=0){retry();return;}
                BluetoothGattService service=g.getService(SERVICE);
                ch=service==null?null:service.getCharacteristic(WRITE);
                if(ch==null||(ch.getProperties()&12)==0){finish("Lamp service FFF3 unavailable");return;}
                if("probe".equals(mode)){
                    prefs.edit().putString("address",address).putBoolean("daily",false).apply();
                    Daily.schedule(Lamp.this);
                    finish("Lamp saved • Try a preview");
                    return;
                }
                ch.setWriteType((ch.getProperties()&8)!=0?2:1);
                if("off".equals(mode))queue.add(Plan.packet(1,0));
                else {
                    level=ramp?current():peak;
                    queue.add(Plan.packet(5,level));
                    queue.add(Plan.packet(1,1));
                    if(color!=0)queue.add(Plan.packet(3,color));
                    queue.add(Plan.packet(5,level));
                }
                write();
            });
        }
        public void onCharacteristicWrite(BluetoothGatt link,BluetoothGattCharacteristic field,int code){
            h.post(()->{
                if(link!=g)return;
                h.removeCallbacks(timeout);
                if(code!=0){retry();return;}
                if(!queue.isEmpty()){h.postDelayed(Lamp.this::write,200);return;}
                if(!ramp){finish("off".equals(mode)?"Off command sent":"Sent brightness "+peak+"%");return;}
                if(start==0)start=SystemClock.elapsedRealtime();
                if(level==peak){finish("Ramp complete • Sent "+peak+"%");return;}
                status(("preview".equals(mode)?"Preview":"Sunrise")+" • Sent "+level+"%");
                tick();
            });
        }
    };
    int current(){
        if(start==0)return 1;
        long elapsed=SystemClock.elapsedRealtime()-start;
        return elapsed>=duration?peak:Math.min(peak-1,Plan.level(peak,(double)elapsed/duration));
    }
    void tick(){
        int next=current();
        if(next!=level){
            level=next;
            queue.add(Plan.packet(5,level));
            write();
        } else h.postDelayed(this::tick,Math.min(5000,duration/240));
    }
    void write(){
        h.removeCallbacks(timeout);
        h.postDelayed(timeout,6000);
        ch.setValue(queue.remove());
        if(!g.writeCharacteristic(ch)) retry();
    }
}
