package org.firstlight.sunrise;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class Home extends Activity {
    static final int BG=0xff14121e,CARD=0xff242132,INK=0xfffff4ed,MUTED=0xffccc1d3,GOLD=0xffffbb81;
    SharedPreferences p;
    Picker picker;
    TextView device, state,summary,time,next,shade;
    Switch daily;
    LinearLayout page;
    boolean pending;
    String requested;
    final SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)->{
        if("address".equals(key))refresh();
        if("status".equals(key))state.setText(p.getString(key,""));
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box(LinearLayout parent,boolean horizontal){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(horizontal?0:1);
        l.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null)parent.addView(l,-1,-2);
        return l;
    }
    GradientDrawable fill(int color){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(22));return d;
    }
    LinearLayout card(){
        LinearLayout l=box(page,false);
        l.setBackground(fill(CARD));
        l.setPadding(dp(18),dp(16),dp(18),dp(16));
        ((LinearLayout.LayoutParams)l.getLayoutParams()).topMargin=dp(14);
        return l;
    }
    TextView text(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(this);
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(4),0,dp(4));
        if(parent!=null)parent.addView(t);
        return t;
    }
    void grow(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    TextView button(LinearLayout row,String title,boolean primary,View.OnClickListener click){
        TextView t=text(row,title,15,primary?BG:INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));
        t.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),fill(primary?GOLD:0xff40394f),null));
        t.setOnClickListener(click);
        grow(t);
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)t.getLayoutParams();
        lp.setMargins(0,dp(9),dp(5),0);
        return t;
    }
    void slider(LinearLayout parent,String name,String key,int min,int max,int def,String suffix){
        TextView title=text(parent,"",16,INK);
        int value=p.getInt(key,def);
        title.setText(name+"   "+value+suffix);
        SeekBar s=new SeekBar(this);
        s.setMin(min);s.setMax(max);s.setProgress(value);
        s.setProgressTintList(ColorStateList.valueOf(GOLD));s.setThumbTintList(ColorStateList.valueOf(GOLD));
        s.setContentDescription(name);
        parent.addView(s,-1,dp(44));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                title.setText(name+"   "+n+suffix);
                if(user){
                    p.edit().putInt(key,n).apply();
                    if(!key.equals("manual"))refresh();
                }
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
    }
    void hero(){
        FrameLayout frame=new FrameLayout(this);
        page.addView(frame,-1,dp(164));
        View sky=new View(this){
            protected void onDraw(Canvas c){
                float w=getWidth(),h=getHeight();
                Paint paint=new Paint(3);
                Path clip=new Path();
                clip.addRoundRect(new RectF(0,0,w,h),dp(24),dp(24),Path.Direction.CW);
                c.clipPath(clip);
                paint.setShader(new LinearGradient(0,0,0,h,new int[]{0xff382d56,0xffba5868,0xffffac63},null,Shader.TileMode.CLAMP));
                c.drawPaint(paint);
                float x=w*.77f,y=h*.68f;
                paint.setShader(new RadialGradient(x,y,h*.61f,0xffffca77,0x00ff9966,Shader.TileMode.CLAMP));
                c.drawPaint(paint);
                paint.setShader(null);
                paint.setColor(0xffffe3a7);c.drawCircle(x,y,h*.235f,paint);
                for(int k=0;k<3;k++){
                    Path path=new Path();path.moveTo(0,h);
                    for(int i=0;i<=100;i++)path.lineTo(w*i/100,h*(.72f+.078f*k+.06f*(float)Math.sin(i*.065+k*2)));
                    path.lineTo(w,h);path.close();
                    paint.setColor(new int[]{0xffa74f61,0xff713e5a,0xff422f4c}[k]);c.drawPath(path,paint);
                }
            }
        };
        frame.addView(sky,-1,-1);
        LinearLayout copy=box(null,false);
        copy.setPadding(dp(20),dp(14),0,0);
        frame.addView(copy,-1,-2);
        text(copy,"DAILY  /  WAKE TIME",11,INK).setLetterSpacing(.1f);
        time=text(copy,"",37,INK);
        time.setTypeface(Typeface.create("sans-serif-medium",0));
        text(copy,"Tap to edit wake time",13,INK);
        frame.setOnClickListener(v->pick());
    }
    void pick(){
        int n=p.getInt("wake",450);
        new TimePickerDialog(this,(v,h,m)->{p.edit().putInt("wake",h*60+m).apply();refresh();},
            n/60,n%60,android.text.format.DateFormat.is24HourFormat(this)).show();
    }
    final String[] names={"Keep current color","Amber","Peach","Rose","White"};
    final int[] colors={0,0xff740e,0xffad6e,0xff527f,0xffffff};
    void palette(){
        new AlertDialog.Builder(this).setTitle("Lamp color • manual and sunrise")
            .setItems(names,(dialog,i)->{
                p.edit().putInt("color",colors[i]).putInt("choice",i).apply();
                refresh();
            }).show();
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        p=Daily.prefs(this);
        ScrollView sc=new ScrollView(this);
        sc.setBackgroundColor(BG);
        sc.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in;
        });
        page=box(null,false);page.setPadding(dp(18),dp(14),dp(18),dp(28));
        sc.addView(page,-1,-2);setContentView(sc);
        LinearLayout header=box(page,true);
        grow(text(header,"First Light",26,INK));
        picker=new Picker(this);
        device=button(header,"Find lamp",false,v->act("choose"));
        text(page,"",4,INK);
        hero();
        LinearLayout morning=card(), row=box(morning,true);
        grow(text(row,"Daily sunrise",21,INK));
        daily=new Switch(this);daily.setContentDescription("Daily sunrise");row.addView(daily);
        daily.setOnClickListener(v->{
            if(daily.isChecked()){daily.setChecked(false);act("enable");}
            else{pending=false;p.edit().putBoolean("daily",false).apply();refresh();}
        });
        summary=text(morning,"",15,GOLD);
        next=text(morning,"",13,MUTED);
        slider(morning,"Duration","minutes",5,60,30," min");
        slider(morning,"Final brightness","peak",2,100,100,"%");
        row=box(morning,true);
        button(row,"Preview 1 min",true,v->act("preview"));
        button(row,"Stop",false,v->act("stop"));
        state=text(page,"",14,GOLD);
        state.setPadding(dp(6),dp(14),0,0);
        LinearLayout manual=card();
        text(manual,"Lamp controls",21,INK);
        slider(manual,"Brightness","manual",1,100,40,"%");
        shade=button(box(manual,true),"",false,v->palette());
        row=box(manual,true);
        button(row,"On / Apply",true,v->act("on"));
        button(row,"Off",false,v->act("off"));
        text(manual,"Color applies to manual light and sunrise. Preview runs from 1% to 25%.",13,MUTED);

        text(page,"Keep Bluetooth on and MeRGBW disconnected. Wake time is independent of your Clock alarm.",13,MUTED);
    }
    String fmt(int n){
        return LocalTime.ofSecondOfDay(Math.floorMod(n,1440)*60L).format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a"));
    }
    void refresh(){
        int n=p.getInt("wake",450),d=p.getInt("minutes",30);
        time.setText(fmt(n));
        summary.setText(fmt(n-d)+"  →  "+fmt(n)+"   ·   Every day");
        device.setText(Daily.selected(p)?"Lamp • "+p.getString("address","").substring(12):"Find lamp");
        boolean enabled=Daily.selected(p)&&p.getBoolean("daily",false)&&Daily.allowed(this)&&Daily.bluetooth(this);
        daily.setChecked(enabled);
        next.setText(!Daily.selected(p)?"Find a lamp before enabling sunrise":enabled?"Next start  "+Plan.next(ZonedDateTime.now(),n,d).format(DateTimeFormatter.ofPattern("EEE, MMM d")):"Schedule off • Tap the switch to enable");
        shade.setText(names[p.getInt("choice",0)]+"   ▾");
        state.setText(p.getString("status","Ready to test • Lamp status is send-only"));
        Daily.schedule(this);
    }
    void act(String action){
        if(!Daily.selected(p))action="choose";
        if(!Daily.bluetooth(this)){
            requested=action;
            requestPermissions(Build.VERSION.SDK_INT>=33?new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_SCAN","android.permission.POST_NOTIFICATIONS"}:new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_SCAN"},1);
            return;
        }
        if(action.equals("choose")){picker.show();return;}
        if(action.equals("enable")){
            if(!Daily.allowed(this)){
                pending=true;
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));
                return;
            }
            p.edit().putBoolean("daily",true).apply();
            refresh();
        }else startForegroundService(new Intent(this,Lamp.class).setAction(action));
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==2){
            if(results.length>0&&results[0]==0)picker.scan();
            else picker.manual();
            return;
        }
        if(requested!=null&&Daily.bluetooth(this))act(requested);
        else Toast.makeText(this,"Allow Nearby devices in app settings",Toast.LENGTH_LONG).show();
        requested=null;
    }
    protected void onResume(){
        super.onResume();
        if(pending&&Daily.allowed(this))p.edit().putBoolean("daily",true).apply();
        pending=false;
        p.registerOnSharedPreferenceChangeListener(listener);
        refresh();
    }
    protected void onPause(){
        p.unregisterOnSharedPreferenceChangeListener(listener);
        picker.close();
        super.onPause();
    }
}
