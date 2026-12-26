package org.firstlight.sunrise;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Random;

final class LightArt extends View {
    final boolean dawn;
    LightArt(Context context, boolean dawn){super(context);this.dawn=dawn;}
    protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),x=w*(dawn?.69f:.30f),y=h*(dawn?.49f:.63f);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Path clip=new Path();
        clip.addRoundRect(new RectF(0,0,w,h),h*.115f,h*.115f,Path.Direction.CW);
        c.clipPath(clip);
        int[] sky=dawn?new int[]{0xff544876,0xffe18a85,0xffffd397}:new int[]{0xff241f49,0xff9f466d,0xffff8854};
        p.setShader(new LinearGradient(0,0,0,h*.72f,sky,null,Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(new RadialGradient(x,y,h*.67f,0xbaffc369,0x00ffb347,Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(null);
        Random rng=new Random(9);
        p.setColor(0x99fff6da);
        for(int i=0;i<32;i++)c.drawCircle(w*rng.nextFloat(),h*.32f*rng.nextFloat(),h*.005f*rng.nextFloat(),p);
        p.setColor(dawn?0xffffedb8:0xffffbe70);
        c.drawCircle(x,y,h*.205f,p);
        for(int k=0;k<3;k++){
            Path path=new Path();path.moveTo(0,h);
            for(int i=0;i<=180;i++){
                double t=i/180.;
                double ridge=.68+.083*k-.27*Math.abs(t-x/w)+.045*Math.sin(14*t+k*4)+.014*Math.sin(47*t+k);
                path.lineTo((float)t*w,h*(float)(ridge+.014*rng.nextDouble()));
            }
            path.lineTo(w,h);path.close();
            p.setColor(new int[]{0xffa85867,0xff643955,0xff34243e}[k]);c.drawPath(path,p);
        }
        p.setShader(new LinearGradient(0,h*.76f,0,h,0xff984e69,0xff3a2948,Shader.TileMode.CLAMP));
        c.drawRect(0,h*.76f,w,h,p);p.setShader(null);
        for(int i=0;i<95;i++){
            float f=rng.nextFloat(),cy=h*(.76f+.24f*f);
            float cx=x+(rng.nextFloat()-.5f)*h*(.22f+.35f*f);
            p.setColor(0x8affca82);p.setAlpha((int)(175*(1-f)));
            c.drawRect(cx-h*.1f*rng.nextFloat(),cy,cx+h*.09f*rng.nextFloat(),cy+h*.008f,p);
        }
        p.setColor(Home.BG);
        Path shore=new Path();shore.moveTo(0,h*.64f);
        shore.quadTo(w*.12f,h*.9f,w*.53f,h*1.02f);shore.lineTo(0,h);shore.close();
        shore.moveTo(w,h*.73f);shore.lineTo(w*.76f,h*.97f);shore.lineTo(w*.52f,h);shore.lineTo(w,h);shore.close();
        c.drawPath(shore,p);
    }
}

final class Wheel extends View {
    final float[] hsv=new float[3];
    Runnable changed;
    Wheel(Context c,int rgb){
        super(c);
        Color.colorToHSV(rgb|0xff000000,hsv);
        setContentDescription("Hue and saturation. Tap to select or enter RGB below.");
    }
    float radius(){return Math.min(getWidth(),getHeight())*.44f;}
    protected void onDraw(Canvas c){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float x=getWidth()/2f,y=getHeight()/2f,r=radius();
        int[] hues=new int[13];
        for(int i=0;i<13;i++)hues[i]=Color.HSVToColor(new float[]{i*30%360,1,hsv[2]});
        p.setShader(new SweepGradient(x,y,hues,null));c.drawCircle(x,y,r,p);
        int center=Color.HSVToColor(new float[]{0,0,hsv[2]});
        p.setShader(new RadialGradient(x,y,r,center,center&0xffffff,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);p.setShader(null);
        double angle=Math.toRadians(hsv[0]);
        x+=r*hsv[1]*Math.cos(angle);y+=r*hsv[1]*Math.sin(angle);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Color.BLACK);p.setStrokeWidth(r*.057f);c.drawCircle(x,y,r*.087f,p);
        p.setColor(Color.WHITE);p.setStrokeWidth(r*.036f);c.drawCircle(x,y,r*.087f,p);
    }
    public boolean onTouchEvent(MotionEvent event){
        float dx=event.getX()-getWidth()/2f,dy=event.getY()-getHeight()/2f;
        if(event.getAction()==MotionEvent.ACTION_DOWN&&Math.hypot(dx,dy)>radius()*1.12)return false;
        if(event.getAction()==MotionEvent.ACTION_CANCEL)return true;
        getParent().requestDisallowInterceptTouchEvent(event.getAction()!=MotionEvent.ACTION_UP);
        hsv[0]=(float)((Math.toDegrees(Math.atan2(dy,dx))+360)%360);
        hsv[1]=(float)Math.min(1,Math.hypot(dx,dy)/radius());
        invalidate();changed.run();
        if(event.getAction()==MotionEvent.ACTION_UP)performClick();
        return true;
    }
    public boolean performClick(){super.performClick();return true;}
}
