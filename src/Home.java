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
    TextView device,state;
    LinearLayout page,body;
    ScrollView scroll;
    String tab,requested,pending;
    final Handler handler=new Handler(Looper.getMainLooper());
    boolean queued;
    final Runnable adjust=()->{queued=false;if(Daily.selected(p)&&Daily.bluetooth(this))act("adjust");};
    final SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)->{
        if("address".equals(key))render();
        if("status".equals(key))status();
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    boolean compact(){
        android.content.res.Configuration c=getResources().getConfiguration();
        return c.screenWidthDp<336*c.fontScale;
    }
    LinearLayout box(LinearLayout parent,boolean horizontal){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(horizontal?0:1);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        if(parent!=null){
            boolean row=parent.getOrientation()==0;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(row?0:-1,-2,row?1:0);
            if(row&&parent.getChildCount()>0)lp.setMarginStart(dp(12));
            parent.addView(l,lp);
        }
        return l;
    }
    void space(LinearLayout l,int size){l.addView(new Space(this),-1,dp(size));}
    GradientDrawable fill(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));return d;
    }
    TextView text(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(this);
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(3),0,dp(3));
        if(parent.getOrientation()==0)parent.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        else parent.addView(t,-1,-2);
        return t;
    }
    Button button(LinearLayout row,String title,int background,View.OnClickListener click){
        Button t=new Button(this);
        t.setAllCaps(false);t.setText(title);t.setTextSize(16);
        t.setTextColor(background==GOLD?BG:INK);t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));t.setMinimumHeight(dp(48));t.setMinWidth(0);t.setMinimumWidth(0);
        t.setStateListAnimator(null);
        t.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x44ffffff),fill(background),null));
        t.setOnClickListener(click);
        t.setPadding(dp(6),dp(8),dp(6),dp(8));
        boolean horiz=row.getOrientation()==0;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(horiz?0:-1,-2,horiz?1:0);
        if(row.getChildCount()>0){
            if(horiz)lp.setMarginStart(dp(8));else lp.topMargin=dp(8);
        }
        row.addView(t,lp);
        return t;
    }
    SeekBar slider(LinearLayout parent,String name,int min,int max,int value,java.util.function.IntConsumer change){
        SeekBar s=new SeekBar(this);s.setMin(min);s.setMax(max);s.setProgress(value);
        s.setProgressTintList(ColorStateList.valueOf(GOLD));s.setThumbTintList(ColorStateList.valueOf(GOLD));
        s.setContentDescription(name);parent.addView(s,-1,dp(48));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){if(user)change.accept(n);}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        return s;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);p=Daily.prefs(this);picker=new Picker(this);
        tab=p.getString("tab","rise");
        Daily.schedule(this);
        scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in;
        });
        page=box(null,false);
        int pad=dp(Math.max(18,(getResources().getConfiguration().screenWidthDp-540)/2));
        page.setPadding(pad,dp(8),pad,dp(24));
        scroll.addView(page,-1,-2);setContentView(scroll);
        LinearLayout header=box(page,!compact());
        text(header,"First Light",24,INK).setTypeface(Typeface.create("sans-serif-medium",0));
        device=button(header,"Find lamp",BG,v->act("choose"));
        device.setTextColor(GOLD);
        device.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        device.setPadding(0,dp(8),0,dp(8));
        space(page,12);
        body=box(page,false);
        state=text(page,"",14,GOLD);state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        space(page,6);
        button(page,"Lamp timer",BG,v->timer()).setTextColor(MUTED);
    }
    String fmt(int n){
        return LocalTime.ofSecondOfDay(n*60L).format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a"));
    }
    void status(){
        state.setText(p.getString("status",""));
        state.setVisibility(state.length()==0?View.GONE:View.VISIBLE);
    }
    boolean manual(){return tab.equals("lamp");}
    boolean dawn(){return tab.equals("rise");}
    String colorKey(){return manual()?"color":tab+"Color";}
    void render(){
        device.setText(Daily.selected(p)?"Lamp "+p.getString("address","").substring(12):"Find lamp");
        body.removeAllViews();
        LinearLayout tabs=box(body,!compact());
        for(String key:new String[]{"rise","set","lamp"}){
            boolean active=tab.equals(key);
            Button t=button(tabs,key.equals("rise")?"Sunrise":key.equals("set")?"Sunset":"Lamp",active?GOLD:CARD,v->{
                tab=key;p.edit().putString("tab",key).apply();render();scroll.scrollTo(0,0);
            });
            t.setSelected(active);
            if(active)t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setContentDescription(t.getText()+(key.equals("lamp")?"":Daily.enabled(p,key)?", daily on":", daily off"));
        }
        space(body,14);
        if(manual())manualControls();else routine();
        status();
    }
    void routine(){
        body.addView(new LightArt(this,dawn()),-1,dp(140));
        LinearLayout line=box(body,true);
        int duration=Plan.minutes(p.getInt(tab+"Start",1290),p.getInt(tab+"End",1320));
        String span=(duration>=60?duration/60+" h ":"")+(duration%60!=0?duration%60+" min":"");
        if(p.getInt(tab+"Start",1290)>p.getInt(tab+"End",1320))span+=" · overnight";
        text(line,"Daily  ·  "+span,16,INK);
        Switch enable=new Switch(this);
        enable.setContentDescription(dawn()?"Daily sunrise":"Daily sunset");
        enable.setChecked(Daily.enabled(p,tab)&&Daily.allowed(this)&&Daily.bluetooth(this)&&Daily.selected(p));
        enable.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{GOLD,MUTED}));
        enable.setMinHeight(dp(48));enable.setMinWidth(dp(48));
        enable.setOnClickListener(v->{
            if(enable.isChecked()){enable.setChecked(false);act("enable");}
            else{p.edit().putBoolean(tab+"Enabled",false).apply();Daily.schedule(this);}
        });
        line.addView(enable);
        LinearLayout pair=box(body,!compact());
        endpoint(box(pair,false),true);
        endpoint(box(pair,false),false);
        space(body,4);
        colorRow(body);
        space(body,12);
        LinearLayout controls=box(body,!compact());
        button(controls,"Preview 1 min",CARD,v->act("preview")).setTextColor(GOLD);
        button(controls,"Stop",CARD,v->act("stop"));
    }
    void endpoint(LinearLayout parent,boolean first){
        String label=first?"Start":"End";
        String key=tab+label;
        String level=tab+(first?"From":"To");
        int n=p.getInt(key,first?1290:1320);
        int value=p.getInt(level,dawn()?(first?1:100):(first?100:0));
        LinearLayout heading=box(parent,true);
        text(heading,label,15,MUTED);
        TextView number=text(heading,value+"%",16,GOLD);number.setGravity(Gravity.END);
        Button t=button(parent,fmt(n),CARD,v->pick(n,newTime->{
            int a=first?newTime:p.getInt(tab+"Start",1290);
            int b=first?p.getInt(tab+"End",1320):newTime;
            if(a==b){notice("Choose two different times");return;}
            if(Daily.enabled(p,"rise")&&Daily.enabled(p,"set")&&
               Plan.overlap(a,b,p.getInt(dawn()?"setStart":"riseStart",1290),p.getInt(dawn()?"setEnd":"riseEnd",1320))){
                notice("Sunrise and sunset overlap. Change a time or disable one.");return;
            }
            p.edit().putInt(key,newTime).apply();Daily.schedule(this);render();
        }));
        t.setTextSize(23);t.setContentDescription(label+" time "+fmt(n));
        slider(parent,label+" brightness",0,100,value,x->{
            number.setText(x+"%");p.edit().putInt(level,x).apply();
        });
    }
    void pick(int n,java.util.function.IntConsumer change){
        new TimePickerDialog(this,(v,h,m)->change.accept(h*60+m),n/60,n%60,
            android.text.format.DateFormat.is24HourFormat(this)).show();
    }
    void manualControls(){
        LinearLayout controls=box(body,!compact());
        button(controls,"On",GOLD,v->act("on"));
        button(controls,"Off",CARD,v->act("off"));
        space(body,12);
        int n=p.getInt("manual",40);
        TextView brightness=text(body,"Brightness   "+n+"%",17,INK);
        slider(body,"Lamp brightness",1,100,n,x->{
            brightness.setText("Brightness   "+x+"%");p.edit().putInt("manual",x).apply();
            if(!queued){queued=true;handler.postDelayed(adjust,85);}
        });
        colorEditor(body,null);
    }
    void notice(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    String hex(int color){return String.format(java.util.Locale.ROOT,"#%06X",color&0xffffff);}
    void colorRow(LinearLayout parent){
        int color=p.getInt(colorKey(),0);
        Button button=button(parent,color==0?"Color   ·   Keep current":"Color   "+hex(color),CARD,v->{
            LinearLayout content=box(null,false);
            AlertDialog dialog=sheet(dawn()?"Sunrise color":"Sunset color",content).create();
            colorEditor(content,dialog);
            dialog.show();
        });
        GradientDrawable dot=fill(color==0?MUTED:color|0xff000000);
        dot.setStroke(dp(1),INK);dot.setBounds(0,0,dp(23),dp(23));
        button.setCompoundDrawablesRelative(dot,null,null,null);button.setPadding(dp(16),dp(8),dp(16),dp(8));
    }
    AlertDialog.Builder sheet(String title,LinearLayout content){
        ScrollView sv=new ScrollView(this);sv.addView(content,-1,-2);
        content.setPadding(dp(18),dp(8),dp(18),dp(8));
        return new AlertDialog.Builder(this).setTitle(title).setView(sv).setNegativeButton("Cancel",null);
    }
    void colorEditor(LinearLayout parent,AlertDialog dialog){
        int current=p.getInt(colorKey(),0);
        Wheel wheel=new Wheel(this,current==0?0xff9a50:current);
        parent.addView(wheel,-1,dp(dialog==null?232:200));
        LinearLayout line=box(parent,!compact());
        EditText input=new EditText(this);input.setTextSize(17);input.setSingleLine();input.setMinHeight(dp(48));
        input.setContentDescription("RGB hex value");input.setSelectAllOnFocus(true);
        if(compact())line.addView(input,-1,-2);else line.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        wheel.changed=()->{
            int rgb=Color.HSVToColor(wheel.hsv);
            input.setText(hex(rgb));input.setError(null);
            GradientDrawable swatch=fill(rgb);swatch.setBounds(0,0,dp(24),dp(24));swatch.setStroke(dp(1),INK);
            input.setCompoundDrawablePadding(dp(8));input.setCompoundDrawables(swatch,null,null,null);
        };
        wheel.changed.run();
        LinearLayout favorites=box(parent,false);
        button(line,"Save color",CARD,v->{
            int rgb=readColor(input);if(rgb==0)return;
            java.util.Set<String> saved=new java.util.TreeSet<>(p.getStringSet("saved",java.util.Collections.emptySet()));
            if(!saved.add(hex(rgb))){notice("Already saved");return;}
            p.edit().putStringSet("saved",saved).apply();swatches(favorites,wheel);notice("Color saved");
        });
        swatches(favorites,wheel);
        button(parent,dialog==null?"Apply to lamp":"Use color",GOLD,v->{
            int rgb=readColor(input);if(rgb==0)return;
            p.edit().putInt(colorKey(),rgb).apply();
            if(dialog!=null){dialog.dismiss();render();}
            else{Color.colorToHSV(rgb|0xff000000,wheel.hsv);wheel.invalidate();wheel.changed.run();act("adjust");}
        });
        if(dialog!=null)button(parent,"Keep lamp color",CARD,v->{
            p.edit().putInt(colorKey(),0).apply();dialog.dismiss();render();
        });
    }
    int readColor(EditText input){
        String value=input.getText().toString().trim();
        if(value.matches("#?[a-fA-F0-9]{6}")){
            int n=Integer.parseInt(value.replace("#",""),16);
            if(n!=0)return n;
        }
        input.setError("Enter six RGB digits. Use Off for black.");input.requestFocus();return 0;
    }
    void swatches(LinearLayout parent,Wheel wheel){
        parent.removeAllViews();
        java.util.Set<String> saved=new java.util.TreeSet<>(p.getStringSet("saved",java.util.Collections.emptySet()));
        if(saved.isEmpty())return;
        HorizontalScrollView strip=new HorizontalScrollView(this);
        LinearLayout row=box(null,true);strip.addView(row);parent.addView(strip,-1,dp(56));
        for(String value:saved){
            Button swatch=button(row,"",Color.parseColor(value),v->{
                Color.colorToHSV(Color.parseColor(value),wheel.hsv);wheel.changed.run();wheel.invalidate();
            });
            swatch.setContentDescription("Saved color "+value);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),dp(48));lp.setMarginEnd(dp(8));swatch.setLayoutParams(lp);
            swatch.setOnLongClickListener(v->{
                new AlertDialog.Builder(this).setMessage("Remove "+value+"?").setNegativeButton("Cancel",null)
                    .setPositiveButton("Remove",(d,i)->{saved.remove(value);p.edit().putStringSet("saved",saved).apply();swatches(parent,wheel);}).show();
                return true;
            });
        }
    }
    void timer(){
        LinearLayout content=box(null,false);
        text(content,"Experimental. Upload replaces the lamp’s daily on/off timer. Fades still need your phone.",15,INK);
        int[] times={p.getInt("timerOn",420),p.getInt("timerOff",1320)};
        for(int j=0;j<2;j++){
            int index=j;
            String label=j==0?"On   ":"Off   ";
            button(content,label+fmt(times[j]),CARD,v->pick(times[index],n->{
                times[index]=n;((Button)v).setText(label+fmt(n));
            }));
        }
        AlertDialog dialog=sheet("Lamp timer",content).create();
        button(content,"Sync clock and upload",GOLD,v->{
            if(times[0]==times[1]){notice("Choose two different times");return;}
            p.edit().putInt("timerOn",times[0]).putInt("timerOff",times[1]).apply();
            dialog.dismiss();act("timer");
        });
        button(content,"Sync clock only",CARD,v->{dialog.dismiss();act("sync");});
        button(content,"Clear lamp timer",CARD,v->new AlertDialog.Builder(this)
            .setMessage("Clear the lamp’s stored on/off timer?").setNegativeButton("Cancel",null)
            .setPositiveButton("Clear",(d,i)->{dialog.dismiss();act("clear");}).show());
        dialog.show();
    }
    void enable(String key){
        if(Daily.enabled(p,key.equals("rise")?"set":"rise")&&Daily.conflict(p)){
            notice("Sunrise and sunset overlap. Change a time first.");return;
        }
        p.edit().putBoolean(key+"Enabled",true).apply();Daily.schedule(this);render();
    }
    void act(String action){
        handler.removeCallbacks(adjust);queued=false;
        if(!Daily.selected(p)&&action.equals("stop")){notice("No active ramp");return;}
        if(!Daily.selected(p))action="choose";
        if(!Daily.bluetooth(this)){
            requested=action;
            requestPermissions(Build.VERSION.SDK_INT>=33?new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_SCAN","android.permission.POST_NOTIFICATIONS"}:new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_SCAN"},1);
            return;
        }
        if(action.equals("choose")){picker.show();return;}
        if(action.equals("preview")){
            int start=p.getInt(tab+"From",dawn()?1:100),end=p.getInt(tab+"To",dawn()?100:0);
            new AlertDialog.Builder(this).setMessage("Preview "+start+"% to "+end+"% over one minute?")
                .setNegativeButton("Cancel",null).setPositiveButton("Start",(d,i)->
                    startForegroundService(new Intent(this,Lamp.class).setAction("preview").putExtra("routine",tab))).show();
            return;
        }
        if(action.equals("enable")){
            if(!Daily.allowed(this)){
                pending=tab;
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));
                return;
            }
            enable(tab);
        }else startForegroundService(new Intent(this,Lamp.class).setAction(action).putExtra("routine",tab));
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
        if(pending!=null&&Daily.allowed(this))enable(pending);
        pending=null;
        p.registerOnSharedPreferenceChangeListener(listener);
        render();
    }
    protected void onPause(){
        p.unregisterOnSharedPreferenceChangeListener(listener);
        picker.close();
        super.onPause();
    }
}
