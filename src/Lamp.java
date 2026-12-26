package org.firstlight.sunrise;

import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.time.*;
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
    int peak,level,attempts,color,from;
    int sentLevel=-1,sentColor=-1;
    boolean manual,ready,busy,idle;
    final Runnable disconnect=()->{reset();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();};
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
        String action=i.getAction();
        boolean live=action.equals("on")||action.equals("adjust")||action.equals("off");
        if(manual && live && Objects.equals(address,prefs.getString("address",null))){
            mode=action;
            idle=false;
            h.removeCallbacks(disconnect);
            if(ready&&!busy)sendManual();
            return START_NOT_STICKY;
        }
        reset();
        manual=live;
        mode=action;
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Lamp.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"lamp").setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("First Light").setContentText(live?"Lamp controls active":"First Light • Lamp control")
            .setContentIntent(open).addAction(0,"Stop",stop).setOngoing(true).build());
        if("stop".equals(mode)){finish("Stopped at current level");return START_NOT_STICKY;}
        address="probe".equals(mode)?i.getStringExtra("candidate"):prefs.getString("address",null);
        boolean scheduled=mode.equals("rise")||mode.equals("set");
        if(!BluetoothAdapter.checkBluetoothAddress(address)||(scheduled&&!Daily.enabled(prefs,mode))){
            finish("Choose a lamp first");return START_NOT_STICKY;
        }
        ramp=scheduled||mode.equals("preview");
        String key=scheduled?mode:i.getStringExtra("routine");
        boolean morning="rise".equals(key);
        from=prefs.getInt(key+"From",morning?1:100);
        peak=prefs.getInt(key+"To",morning?100:0);
        color=prefs.getInt(key+"Color",0);
        duration=60000L;
        if(scheduled){
            ZonedDateTime now=ZonedDateTime.now();
            duration=Duration.between(now,Plan.next(now,prefs.getInt(key+"End",morning?450:1320))).toMillis();
            int length=Plan.minutes(prefs.getInt(key+"Start",morning?420:1290),prefs.getInt(key+"End",morning?450:1320));
            if(duration>(length+61L)*60000 || duration<1){
                finish("Missed schedule • Check times");return START_NOT_STICKY;
            }
        }
        start=SystemClock.elapsedRealtime();
        attempts=0;
        lock.acquire((ramp?duration:0)+120000);
        connect();
        return START_NOT_STICKY;
    }
    void reset(){
        h.removeCallbacksAndMessages(null);
        stopScan();
        queue.clear();
        sentLevel=sentColor=-1;
        busy=ready=idle=false;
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
                && (attempts==2||mode.equals("probe")) && (scanner=adapter.getBluetoothLeScanner())!=null){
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
        if(idle){disconnect.run();return;}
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
                    prefs.edit().putString("address",address).putBoolean("riseEnabled",false).putBoolean("setEnabled",false).apply();
                    Daily.schedule(Lamp.this);
                    finish("Lamp saved • Try a preview");
                    return;
                }
                ch.setWriteType((ch.getProperties()&8)!=0?2:1);
                ready=true;
                h.removeCallbacks(timeout);
                if(manual){sendManual();return;}
                if(!ramp){
                    queue.add(Plan.clock(LocalDateTime.now()));
                    if(!mode.equals("sync"))queue.add(Plan.timer(mode.equals("timer"),
                        prefs.getInt("timerOn",420),prefs.getInt("timerOff",1320)));
                }else{
                    level=current();
                    if(level==0)queue.add(Plan.packet(1,0));
                    else powerOn(level,color);
                }
                write();
            });
        }
        public void onCharacteristicWrite(BluetoothGatt link,BluetoothGattCharacteristic field,int code){
            h.post(()->{
                if(link!=g)return;
                h.removeCallbacks(timeout);
                if(code!=0){retry();return;}
                if(!queue.isEmpty()){h.postDelayed(Lamp.this::write,manual?65:160);return;}
                busy=false;
                if(manual){sendManual();return;}
                if(!ramp){
                    finish(mode.equals("sync")?"Clock sync sent":mode.equals("timer")?"Daily timer sent":"Timer clear sent");
                    return;
                }
                if(SystemClock.elapsedRealtime()-start>=duration&&level==peak){
                    finish(peak==0?"Off sent":"Finished at "+peak+"%");return;
                }
                status((mode.equals("preview")?"Preview":mode.equals("rise")?"Sunrise":"Sunset")+" · "+level+"%");
                tick();
            });
        }
    };
    void powerOn(int value,int rgb){
        queue.add(Plan.packet(5,value));
        queue.add(Plan.packet(1,1));
        if(rgb!=0)queue.add(Plan.packet(3,rgb));
        queue.add(Plan.packet(5,value));
    }
    // Only one GATT write at a time. Re-read the latest slider position after
    // each batch, so dragging cannot leave a backlog of intermediate values.
    void sendManual(){
        int target=mode.equals("off")?0:prefs.getInt("manual",40);
        int rgb=prefs.getInt("color",0);
        if(target==0){
            if(sentLevel!=0)queue.add(Plan.packet(1,0));
        }else if(sentLevel<=0||mode.equals("on")){
            powerOn(target,rgb);
            mode="adjust";
        }else{
            if(rgb!=0&&rgb!=sentColor)queue.add(Plan.packet(3,rgb));
            if(target!=sentLevel||rgb!=sentColor)queue.add(Plan.packet(5,target));
        }
        sentLevel=target;
        sentColor=rgb;
        if(!queue.isEmpty()){write();return;}
        idle=true;
        status(target==0?"Off sent":"Sent "+target+"%");
        h.postDelayed(disconnect,45000);
    }
    int current(){
        return Plan.level(from,peak,SystemClock.elapsedRealtime()-start,duration);
    }
    void tick(){
        int next=current();
        long left=duration-(SystemClock.elapsedRealtime()-start);
        if(next!=level){
            boolean turnOn=level==0;
            level=next;
            if(turnOn)powerOn(level,color);
            else queue.add(level==0?Plan.packet(1,0):Plan.packet(5,level));
            write();
        }else if(left<=0&&level==peak)finish("Finished at "+peak+"%");
        else {
            long delta=Math.max(1,Math.abs(peak-from));
            long due=(duration*(Math.abs(level-from)+1)+delta-1)/delta;
            h.postDelayed(this::tick,Math.max(1,Math.min(left,start+due-SystemClock.elapsedRealtime())));
        }
    }
    void write(){
        busy=true;
        h.removeCallbacks(timeout);
        h.postDelayed(timeout,6000);
        ch.setValue(queue.remove());
        try{
            if(!g.writeCharacteristic(ch)) retry();
        }catch(SecurityException e){finish("Allow Nearby devices in Settings");}
    }
}
