package com.shinecon.vr;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import android.widget.FrameLayout;
import android.content.pm.PackageManager;

public class MainActivity extends Activity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private VrView vrView;
    private CameraPreview cameraPreview;
    private boolean passthroughMode = false;
    private final float[] rotationMatrix = new float[9];
    private final float[] orientation = new float[3];
    private float yawZero = 0f, pitchZero = 0f;
    private boolean powerSaving = true;
    private boolean pinned = false;
    private boolean effectsEnabled = true, curvedScreen = false, screenVisible = true;
    private float screenScale = 1.0f;
    private int weatherMode=1;
    private boolean secondScreen=false;
    private boolean stereoMode=true;
    private int renderQuality=1;
    private float screenAspect=1.777f;
    private float screenOffsetX=0f, screenOffsetY=0f;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
        prefs = getSharedPreferences("shinecon_vr", MODE_PRIVATE);
        powerSaving = prefs.getBoolean("power_saving", true);
        pinned = prefs.getBoolean("pinned", false);
        effectsEnabled = prefs.getBoolean("effects", true);
        curvedScreen = prefs.getBoolean("curved_screen", false);
        screenVisible = prefs.getBoolean("screen_visible", true);
        screenScale = prefs.getFloat("screen_scale", 1.0f);
        weatherMode=prefs.getInt("weather_mode",1); secondScreen=prefs.getBoolean("second_screen",false); screenAspect=prefs.getFloat("screen_aspect",1.777f); stereoMode=prefs.getBoolean("stereo_mode",true); passthroughMode=prefs.getBoolean("passthrough_mode",false); renderQuality=prefs.getInt("render_quality",1); screenOffsetX=prefs.getFloat("screen_offset_x",0f); screenOffsetY=prefs.getFloat("screen_offset_y",0f);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        FrameLayout root = new FrameLayout(this);
        cameraPreview = new CameraPreview(this);
        cameraPreview.setVisibility(View.GONE);
        vrView = new VrView(this);
        vrView.setEnvironment(prefs.getInt("environment", 0));
        vrView.setScreenScale(screenScale);
        vrView.setCurvedScreen(curvedScreen);
        vrView.setEffectsEnabled(effectsEnabled);
        vrView.setWeatherMode(weatherMode); vrView.setSecondScreen(secondScreen); vrView.setScreenAspect(screenAspect);
        vrView.setScreenVisible(screenVisible);
        vrView.setStereoMode(stereoMode);
        vrView.setScreenOffset(screenOffsetX,screenOffsetY);
        vrView.setRenderQuality(renderQuality);
        root.addView(cameraPreview, new FrameLayout.LayoutParams(-1, -1));
        root.addView(vrView, new FrameLayout.LayoutParams(-1, -1));
        if (passthroughMode) { vrView.setVisibility(View.GONE); cameraPreview.setVisibility(View.VISIBLE); }
        root.addView(new DockOverlay(), new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        vrView.onResume();
        if (cameraPreview != null && passthroughMode && checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) cameraPreview.startCamera();
        if (rotationSensor != null) sensorManager.registerListener(this, rotationSensor, (powerSaving ? SensorManager.SENSOR_DELAY_UI : SensorManager.SENSOR_DELAY_GAME));
    }
    @Override protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (cameraPreview != null) cameraPreview.stopCamera();
        if (vrView != null) vrView.onPause();
        super.onPause();
    }
    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.getOrientation(rotationMatrix, orientation);
        if (!pinned) vrView.setHeadOrientation(orientation[0] - yawZero, orientation[1] - pitchZero, orientation[2]);
    }
    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 71 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED && passthroughMode) cameraPreview.startCamera();
        else if (requestCode == 71 && (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED)) android.widget.Toast.makeText(this, "يلزم السماح بالكاميرا لتشغيل وضع العالم الحقيقي", android.widget.Toast.LENGTH_LONG).show();
    }

    private final class DockOverlay extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String[] labels = {"البيئات", "تطبيقاتي", "الشاشة", "التحكم", "الإعدادات"};
        private int selected = 0;
        private int selectedEnvironment = prefs.getInt("environment", 0);
        private boolean screenVisible = MainActivity.this.screenVisible;
        private boolean expanded = true;
        private final ArrayList<ResolveInfo> launchableApps = new ArrayList<>();
        private boolean touchController = true;
        private int renderQuality = MainActivity.this.renderQuality;
        private int appPage = 0;
        private int focusedAppSlot = 0;

        DockOverlay() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); setFocusable(true); setFocusableInTouchMode(true); loadLaunchableApps(); requestFocus(); }

        private void loadLaunchableApps() {
            Intent query = new Intent(Intent.ACTION_MAIN, null);
            query.addCategory(Intent.CATEGORY_LAUNCHER);
            launchableApps.clear();
            for (ResolveInfo candidate : getPackageManager().queryIntentActivities(query, 0)) {
                if (!getPackageName().equals(candidate.activityInfo.packageName)) launchableApps.add(candidate);
            }
            Collections.sort(launchableApps, new Comparator<ResolveInfo>() {
                @Override public int compare(ResolveInfo a, ResolveInfo b) {
                    return a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString());
                }
            });
        }

        private void drawInstalledApps(Canvas c, float cx, float w, float top, float panelW, float panelH) {
            if (launchableApps.isEmpty()) {
                p.setColor(0xFFD5E0E7); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.max(14,w*.026f));
                c.drawText("لم يتم العثور على تطبيقات",cx,top+panelH*.58f,p); return;
            }
            int pageCount=Math.max(1,(launchableApps.size()+5)/6);
            appPage=Math.max(0,Math.min(appPage,pageCount-1));
            int startIndex=appPage*6;
            int count=Math.min(6,launchableApps.size()-startIndex);
            float gap=8, cellW=(panelW*.90f-gap*2)/3f, cellH=panelH*.30f;
            for(int i=0;i<count;i++) {
                int col=i%3,row=i/3; float x=cx-panelW*.45f+col*(cellW+gap), y=top+panelH*.32f+row*(cellH+7);
                RectF card=new RectF(x,y,x+cellW,y+cellH);
                p.setColor((i==focusedAppSlot)?0xFF246E69:0xFF293744); c.drawRoundRect(card,10,10,p);
                if(i==focusedAppSlot){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3f);p.setColor(0xFF72E0D0);c.drawRoundRect(card,10,10,p);p.setStyle(Paint.Style.FILL);}
                try {
                    Drawable icon=launchableApps.get(startIndex+i).loadIcon(getPackageManager());
                    int side=(int)Math.min(cellH*.52f,cellW*.22f);
                    icon.setBounds((int)(card.centerX()-side/2f),(int)(y+5),(int)(card.centerX()+side/2f),(int)(y+5+side));
                    icon.draw(c);
                } catch (Exception ignored) { }
                String name=launchableApps.get(startIndex+i).loadLabel(getPackageManager()).toString();
                p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.min(16f,Math.max(9f,w*.017f)));
                if(name.length()>17) name=name.substring(0,16)+"…";
                c.drawText(name,card.centerX(),card.bottom-7,p);
            }
            float navY=top+panelH*.925f, navH=panelH*.105f, navW=panelW*.23f;
            p.setColor(0xFF293744);
            RectF prev=new RectF(cx-panelW*.40f,navY-navH*.5f,cx-panelW*.17f,navY+navH*.5f);
            RectF refresh=new RectF(cx-navW*.5f,navY-navH*.5f,cx+navW*.5f,navY+navH*.5f);
            RectF next=new RectF(cx+panelW*.17f,navY-navH*.5f,cx+panelW*.40f,navY+navH*.5f);
            c.drawRoundRect(prev,7,7,p); c.drawRoundRect(refresh,7,7,p); c.drawRoundRect(next,7,7,p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.max(9,w*.016f));
            c.drawText("السابق",prev.centerX(),navY+p.getTextSize()*.34f,p);
            c.drawText((appPage+1)+" / "+pageCount,refresh.centerX(),navY+p.getTextSize()*.34f,p);
            c.drawText("التالي",next.centerX(),navY+p.getTextSize()*.34f,p);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if(stereoMode) {
                float half = getWidth() / 2f;
                drawEye(canvas, 0, half);
                drawEye(canvas, half, getWidth());
            } else {
                drawEye(canvas, 0, getWidth());
            }
        }

        private void drawEye(Canvas c, float eyeLeft, float eyeRight) {
            float w = eyeRight-eyeLeft, cx=(eyeLeft+eyeRight)/2f, h=getHeight();
            float dockW=w*.88f, dockH=Math.max(74,h*.17f);
            float left=cx-dockW/2f, top=h-dockH-h*.055f;
            if (selected == 0) drawEnvironmentPanel(c,cx,w,h,top);
            else drawSectionPanel(c,cx,w,h,top);
            if (!expanded) {
                RectF pill=new RectF(cx-w*.15f,h-h*.12f,cx+w*.15f,h-h*.035f);
                p.setColor(0xEE17232E); c.drawRoundRect(pill,24,24,p);
                p.setColor(0xFF56C7B5); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
                c.drawRoundRect(new RectF(pill.left+8,pill.top+8,pill.right-8,pill.bottom-8),18,18,p);
                p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(Math.max(13,w*.028f)); c.drawText("☰",cx,pill.centerY()+p.getTextSize()*.35f,p);
                return;
            }
            p.setColor(0xE817222D); c.drawRoundRect(new RectF(left,top,left+dockW,top+dockH),22,22,p);
            float cell=dockW/5f;
            for(int i=0;i<5;i++) {
                float x=left+cell*(i+.5f), cy=top+dockH*.43f;
                if(i==selected) {
                    p.setColor(0xFF246E69);
                    c.drawRoundRect(new RectF(x-cell*.39f,top+7,x+cell*.39f,top+dockH-7),16,16,p);
                }
                drawIcon(c,i,x,cy,Math.min(cell*.19f,dockH*.20f),i==selected?0xFF72E0D0:0xFFD4DEE5);
                if(i==selected) {
                    p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
                    p.setTextSize(Math.min(22f,Math.max(14f,w*.030f)));
                    c.drawText(labels[i],x,top+dockH*.88f,p);
                }
            }
            p.setColor(0xFF9EABB6); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(21f,Math.max(12f,w*.024f)));
            c.drawText("SHINECON VR",cx,top-9,p);
            RectF mode=new RectF(cx+w*.29f,h*.045f,cx+w*.46f,h*.12f);
            p.setColor(0xE817222D); c.drawRoundRect(mode,14,14,p);
            p.setColor(0xFF72E0D0); p.setTextSize(Math.max(9,w*.017f));
            c.drawText(stereoMode?"VR 3D":(passthroughMode?"العالم الحقيقي":"2D كاملة"),mode.centerX(),mode.centerY()+p.getTextSize()*.34f,p);
        }

        private void drawEnvironmentPanel(Canvas c,float cx,float w,float h,float dockTop) {
            float panelW=w*.90f, panelH=h*.29f, left=cx-panelW/2f, top=dockTop-panelH-h*.035f;
            p.setColor(0xE817222D); c.drawRoundRect(new RectF(left,top,left+panelW,top+panelH),20,20,p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(29f,Math.max(18f,w*.034f)));
            c.drawText("اختر البيئة",cx,top+panelH*.23f,p);
            String[] names={"غابة ليلية","مخيم","شاطئ","جبال","مدينة","فضاء"};
            int[] colors={0xFF315A52,0xFF75543A,0xFF247B9A,0xFF687D91,0xFF48566D,0xFF465A91};
            float gap=5, itemW=(panelW*.90f-gap*5)/6f, y=top+panelH*.38f;
            for(int i=0;i<6;i++) {
                float x=left+panelW*.05f+i*(itemW+gap);
                RectF card=new RectF(x,y,x+itemW,y+panelH*.43f);
                p.setColor(i==selectedEnvironment?0xFF246E69:0xFF293744); c.drawRoundRect(card,12,12,p);
                p.setColor(colors[i]); c.drawCircle(card.centerX(),card.centerY()-panelH*.035f,Math.min(itemW*.18f,panelH*.11f),p);
                p.setColor(Color.WHITE); p.setTextSize(Math.min(21f,Math.max(12f,w*.024f)));
                c.drawText(names[i],card.centerX(),card.bottom-panelH*.045f,p);
            }
            String[] weatherNames={"متوقف","مطر","ثلج","ضباب"};
            p.setColor(0xFFD5E0E7); p.setTextSize(Math.min(20f,Math.max(11f,w*.023f))); c.drawText("المؤثر: "+(effectsEnabled?weatherNames[weatherMode]:"متوقف"),cx,top+panelH*.78f,p);
            p.setColor(0xFF246E69); c.drawRoundRect(new RectF(cx-panelW*.28f,top+panelH*.84f,cx+panelW*.28f,top+panelH*.96f),8,8,p);
            p.setColor(Color.WHITE); c.drawText("تغيير المؤثر",cx,top+panelH*.93f,p);
        }

        private void drawSectionPanel(Canvas c,float cx,float w,float h,float dockTop) {
            float panelW=w*.90f, panelH=h*.29f, left=cx-panelW/2f, top=dockTop-panelH-h*.035f;
            p.setColor(0xE817222D); c.drawRoundRect(new RectF(left,top,left+panelW,top+panelH),20,20,p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(29f,Math.max(18f,w*.034f)));
            String heading=labels[selected];
            c.drawText(heading,cx,top+panelH*.25f,p);
            String[] lines;
            if(selected==1) { drawInstalledApps(c,cx,w,top,panelW,panelH); return; }
            else if(selected==2) lines=new String[]{screenVisible?"الشاشة الافتراضية: ظاهرة":"الشاشة الافتراضية: مخفية","الحجم: "+Math.round(screenScale*100)+"% • "+(curvedScreen?"منحنية":"مسطحة")+" • "+(secondScreen?"شاشتان":"شاشة واحدة")};
            else if(selected==3) lines=new String[]{MainActivity.this.pinned?"الاتجاه مثبت":"الاتجاه غير مثبت","اللمس وأزرار Bluetooth مدعومة"};
            else lines=new String[]{"الطاقة: "+(powerSaving?"توفير ذكي":"أداء أعلى"),"مستوى المؤثرات: "+(renderQuality==0?"منخفض":renderQuality==1?"متوازن":"كامل")};
            p.setTextSize(Math.min(25f,Math.max(15f,w*.029f))); p.setColor(0xFFD5E0E7);
            c.drawText(lines[0],cx,top+panelH*.53f,p);
            c.drawText(lines[1],cx,top+panelH*.70f,p);
            if(selected==3 || selected==4) {
                String[] actions=selected==3?new String[]{"تثبيت الاتجاه","إعادة التوسيط","معلومات التحكم"}:new String[]{"توفير ذكي","جودة العرض","إعادة التوسيط"};
                float aw=panelW/3f;
                for(int k=0;k<3;k++) {
                    float ax=left+aw*(k+.5f);
                    p.setColor(0xFF246E69);
                    c.drawRoundRect(new RectF(ax-aw*.46f,top+panelH*.78f,ax+aw*.46f,top+panelH*.94f),9,9,p);
                    p.setColor(Color.WHITE); p.setTextSize(Math.min(18f,Math.max(10f,w*.019f)));
                    c.drawText(actions[k],ax,top+panelH*.885f,p);
                }
            } else if(selected==2) {
                p.setColor(0xFF293744);
                String[] controls={"−","+","نسبة",curvedScreen?"مسطح":"منحني",secondScreen?"شاشة 1":"شاشة 2","↔","↕",screenVisible?"إخفاء":"إظهار","إعادة"};
                float step=panelW/9f;
                for(int k=0;k<9;k++){float bx=left+step*(k+0.5f);c.drawRoundRect(new RectF(bx-step*.46f,top+panelH*.77f,bx+step*.46f,top+panelH*.94f),8,8,p);p.setColor(Color.WHITE);p.setTextSize(Math.min(14f,Math.max(7f,w*.0135f)));c.drawText(controls[k],bx,top+panelH*.89f,p);p.setColor(0xFF293744);}
            }
        }

        private void drawIcon(Canvas c,int type,float x,float y,float r,int color) {
            p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2,r*.18f));
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            switch(type) {
                case 0: // landscape
                    c.drawRoundRect(new RectF(x-r,y-r*.72f,x+r,y+r*.72f),4,4,p);
                    Path mountain=new Path(); mountain.moveTo(x-r*.78f,y+r*.42f); mountain.lineTo(x-r*.15f,y-r*.25f);
                    mountain.lineTo(x+r*.18f,y+r*.12f); mountain.lineTo(x+r*.48f,y-r*.18f); mountain.lineTo(x+r*.8f,y+r*.42f); c.drawPath(mountain,p);
                    c.drawCircle(x+r*.48f,y-r*.42f,r*.12f,p); break;
                case 1: // apps
                    float d=r*.58f; c.drawRoundRect(new RectF(x-r,y-r,x-d*.15f,y-d*.15f),4,4,p);
                    c.drawRoundRect(new RectF(x+d*.15f,y-r,x+r,y-d*.15f),4,4,p);
                    c.drawRoundRect(new RectF(x-r,y+d*.15f,x-d*.15f,y+r),4,4,p);
                    c.drawRoundRect(new RectF(x+d*.15f,y+d*.15f,x+r,y+r),4,4,p); break;
                case 2: // screen
                    c.drawRoundRect(new RectF(x-r,y-r*.65f,x+r,y+r*.65f),5,5,p);
                    c.drawLine(x-r*.35f,y+r*.9f,x+r*.35f,y+r*.9f,p);
                    c.drawLine(x,y+r*.65f,x,y+r*.9f,p); break;
                case 3: // controller
                    c.drawRoundRect(new RectF(x-r*1.15f,y-r*.55f,x+r*1.15f,y+r*.55f),r*.35f,r*.35f,p);
                    c.drawLine(x-r*.65f,y,x-r*.25f,y,p); c.drawLine(x-r*.45f,y-r*.2f,x-r*.45f,y+r*.2f,p);
                    c.drawCircle(x+r*.48f,y-r*.13f,r*.09f,p); c.drawCircle(x+r*.72f,y+r*.13f,r*.09f,p); break;
                default: // settings
                    c.drawCircle(x,y,r*.72f,p); c.drawCircle(x,y,r*.25f,p);
                    for(int a=0;a<8;a++){ double t=a*Math.PI/4; float x1=x+(float)Math.cos(t)*r*.78f,y1=y+(float)Math.sin(t)*r*.78f;
                        float x2=x+(float)Math.cos(t)*r*1.08f,y2=y+(float)Math.sin(t)*r*1.08f; c.drawLine(x1,y1,x2,y2,p); }
            }
            p.setStyle(Paint.Style.FILL);
        }


        private void launchAppAt(float local,float y,float cx,float panelW,float panelH,float panelTop) {
            if (launchableApps.isEmpty()) return;
            float gap=8f, cellW=(panelW*.90f-gap*2f)/3f, cellH=panelH*.30f;
            float startX=cx-panelW*.45f, startY=panelTop+panelH*.32f;
            if(y>=panelTop+panelH*.905f) {
                float rel=(local-(cx-panelW*.45f))/panelW;
                if(rel<0.34f) appPage=Math.max(0,appPage-1);
                else if(rel>0.66f) appPage=Math.min(Math.max(0,(launchableApps.size()-1)/6),appPage+1);
                else loadLaunchableApps();
                invalidate(); return;
            }
            int col=(int)((local-startX)/(cellW+gap));
            int row=(int)((y-startY)/(cellH+7f));
            if(col<0||col>=3||row<0||row>=2) return;
            float cardLeft=startX+col*(cellW+gap), cardTop=startY+row*(cellH+7f);
            if(local<cardLeft||local>cardLeft+cellW||y<cardTop||y>cardTop+cellH) return;
            int index=appPage*6+row*3+col;
            if(index>=launchableApps.size()) return;
            focusedAppSlot=index%6;
            launchAppIndex(index);
        }

        private void launchAppIndex(int index) {
            if(index<0 || index>=launchableApps.size()) return;
            ResolveInfo info=launchableApps.get(index);
            try {
                Intent launch=new Intent(Intent.ACTION_MAIN);
                launch.addCategory(Intent.CATEGORY_LAUNCHER);
                launch.setClassName(info.activityInfo.packageName,info.activityInfo.name);
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            } catch(android.content.ActivityNotFoundException ex) {
                android.widget.Toast.makeText(MainActivity.this,"هذا التطبيق لا يوفّر شاشة تشغيل متاحة",android.widget.Toast.LENGTH_LONG).show();
            } catch(SecurityException ex) {
                android.widget.Toast.makeText(MainActivity.this,"منع Android تشغيل هذا التطبيق من هنا",android.widget.Toast.LENGTH_LONG).show();
            } catch(Exception ex) {
                android.widget.Toast.makeText(MainActivity.this,"تعذر فتح التطبيق: "+info.loadLabel(getPackageManager()),android.widget.Toast.LENGTH_LONG).show();
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if(e.getAction()!=MotionEvent.ACTION_UP) return true;
            float half=getWidth()/2f, x=e.getX(), y=e.getY();
            float w=stereoMode?half:getWidth();
            float local=stereoMode?(x<half?x:x-half):x;
            float cx=w/2f,h=getHeight(),dockW=w*.88f,dockH=Math.max(74,h*.17f);
            if(y>=h*.045f && y<=h*.12f && local>=cx+w*.29f && local<=cx+w*.46f) {
                if (stereoMode) { stereoMode=false; passthroughMode=false; }
                else if (!passthroughMode) { stereoMode=false; passthroughMode=true; }
                else { passthroughMode=false; stereoMode=true; }
                prefs.edit().putBoolean("stereo_mode",stereoMode).putBoolean("passthrough_mode",passthroughMode).apply();
                vrView.setStereoMode(stereoMode);
                vrView.setVisibility(passthroughMode ? View.GONE : View.VISIBLE);
                cameraPreview.setVisibility(passthroughMode ? View.VISIBLE : View.GONE);
                if (passthroughMode) {
                    if (checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) cameraPreview.startCamera();
                    else requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 71);
                } else cameraPreview.stopCamera();
                invalidate(); return true;
            }
            float left=cx-dockW/2f,top=h-dockH-h*.055f;
            if(!expanded){ expanded=true; invalidate(); return true; }
            if(y>=top-18 && y<=top+dockH+12 && local>=left && local<=left+dockW) {
                int index=(int)((local-left)/(dockW/5f));
                selected=Math.max(0,Math.min(4,index));
            } else if(y>=top-h*.29f && y<top-8) {
                float panelW=w*.90f, panelH=h*.29f, panelLeft=cx-panelW/2f, panelTop=top-panelH-h*.035f;
                if(local>=panelLeft && local<=panelLeft+panelW && y>=panelTop && y<=panelTop+panelH) {
                    if(selected==1) {
                        launchAppAt(local,y,cx,panelW,panelH,panelTop);
                    } else if(selected==0 && y>=panelTop+panelH*.38f && y<=panelTop+panelH*.81f) {
                        float itemW=(panelW*.90f-25f)/6f;
                        selectedEnvironment=Math.max(0,Math.min(5,(int)((local-(panelLeft+panelW*.05f))/(itemW+5f))));
                        vrView.setEnvironment(selectedEnvironment);
                        prefs.edit().putInt("environment",selectedEnvironment).apply();
                    } else if(selected==0 && y>panelTop+panelH*.82f) {
                        weatherMode=(weatherMode+1)%4; effectsEnabled=weatherMode!=0; vrView.setEffectsEnabled(effectsEnabled); vrView.setWeatherMode(weatherMode); prefs.edit().putBoolean("effects",effectsEnabled).putInt("weather_mode",weatherMode).apply();
                    } else if(selected==2 && y>=panelTop+panelH*.64f && y<panelTop+panelH*.76f) {
                        screenVisible=!screenVisible; MainActivity.this.screenVisible=screenVisible; vrView.setScreenVisible(screenVisible); prefs.edit().putBoolean("screen_visible",screenVisible).apply();
                    } else if(selected==2 && y>=panelTop+panelH*.76f) {
                        int control=Math.max(0,Math.min(8,(int)((local-panelLeft)/(panelW/9f))));
                        if(control==0) screenScale=Math.max(.65f,screenScale-.1f);
                        else if(control==1) screenScale=Math.min(1.45f,screenScale+.1f);
                        else if(control==2) { screenAspect=screenAspect>2.0f?1.333f:(screenAspect<1.5f?1.777f:2.333f); vrView.setScreenAspect(screenAspect); }
                        else if(control==3) { curvedScreen=!curvedScreen; vrView.setCurvedScreen(curvedScreen); }
                        else if(control==4) { secondScreen=!secondScreen; vrView.setSecondScreen(secondScreen); }
                        else if(control==5) screenOffsetX=screenOffsetX>=0.45f?-0.45f:screenOffsetX+0.15f;
                        else if(control==6) screenOffsetY=screenOffsetY>=0.25f?-0.25f:screenOffsetY+0.10f;
                        else if(control==7) { screenVisible=!screenVisible; MainActivity.this.screenVisible=screenVisible; vrView.setScreenVisible(screenVisible); }
                        else { screenScale=1f;screenOffsetX=0f;screenOffsetY=0f;screenAspect=1.777f;curvedScreen=false;secondScreen=false;vrView.setScreenAspect(screenAspect);vrView.setCurvedScreen(false);vrView.setSecondScreen(false); }
                        vrView.setScreenScale(screenScale);vrView.setScreenOffset(screenOffsetX,screenOffsetY);
                        prefs.edit().putFloat("screen_scale",screenScale).putFloat("screen_offset_x",screenOffsetX).putFloat("screen_offset_y",screenOffsetY).putFloat("screen_aspect",screenAspect).putBoolean("curved_screen",curvedScreen).putBoolean("second_screen",secondScreen).putBoolean("screen_visible",screenVisible).apply();
                    } else if((selected==3 || selected==4) && y>=panelTop+panelH*.76f) {
                        int action=Math.max(0,Math.min(2,(int)((local-panelLeft)/(panelW/3f))));
                        if(selected==3) {
                            if(action==0) { MainActivity.this.pinned=!MainActivity.this.pinned; prefs.edit().putBoolean("pinned",MainActivity.this.pinned).apply(); }
                            else if(action==1) { yawZero=orientation[0]; pitchZero=orientation[1]; vrView.setHeadOrientation(0f,0f,0f); MainActivity.this.pinned=false; prefs.edit().putBoolean("pinned",false).apply(); }
                            else { android.widget.Toast.makeText(MainActivity.this,"استخدم اللمس أو أزرار الاتجاه و A في يد Bluetooth",android.widget.Toast.LENGTH_LONG).show(); }
                        } else {
                            if(action==0) {
                                powerSaving=!powerSaving;
                                prefs.edit().putBoolean("power_saving",powerSaving).apply();
                                if(rotationSensor!=null) { sensorManager.unregisterListener(MainActivity.this); sensorManager.registerListener(MainActivity.this,rotationSensor,powerSaving?SensorManager.SENSOR_DELAY_UI:SensorManager.SENSOR_DELAY_GAME); }
                            } else if(action==1) {
                                renderQuality=(renderQuality+1)%3; MainActivity.this.renderQuality=renderQuality;
                                vrView.setRenderQuality(renderQuality); prefs.edit().putInt("render_quality",renderQuality).apply();
                            } else { yawZero=orientation[0]; pitchZero=orientation[1]; vrView.setHeadOrientation(0f,0f,0f); }
                        }
                    }
                }
            } else if(y>h*.90f) expanded=false;
            invalidate(); return true;
        }

        @Override public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
            if(keyCode==android.view.KeyEvent.KEYCODE_DPAD_LEFT) { selected=Math.max(0,selected-1); invalidate(); return true; }
            if(keyCode==android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { selected=Math.min(4,selected+1); invalidate(); return true; }
            if(selected==1 && keyCode==android.view.KeyEvent.KEYCODE_DPAD_LEFT) { focusedAppSlot=Math.max(0,focusedAppSlot-1); invalidate(); return true; }
            if(selected==1 && keyCode==android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { focusedAppSlot=Math.min(5,focusedAppSlot+1); invalidate(); return true; }
            if(selected==1 && keyCode==android.view.KeyEvent.KEYCODE_DPAD_UP) { appPage=Math.max(0,appPage-1); invalidate(); return true; }
            if(selected==1 && keyCode==android.view.KeyEvent.KEYCODE_DPAD_DOWN) { appPage=Math.min(Math.max(0,(launchableApps.size()-1)/6),appPage+1); invalidate(); return true; }
            if(keyCode==android.view.KeyEvent.KEYCODE_ENTER || keyCode==android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode==android.view.KeyEvent.KEYCODE_BUTTON_A) {
                if(selected==0) { selectedEnvironment=(selectedEnvironment+1)%6; vrView.setEnvironment(selectedEnvironment); prefs.edit().putInt("environment",selectedEnvironment).apply(); }
                else if(selected==1 && !launchableApps.isEmpty()) {
                    launchAppIndex(Math.min(appPage*6+focusedAppSlot,launchableApps.size()-1));
                } else if(selected==3) { MainActivity.this.pinned=!MainActivity.this.pinned; prefs.edit().putBoolean("pinned",MainActivity.this.pinned).apply(); }
                else if(selected==4) { yawZero=orientation[0]; pitchZero=orientation[1]; vrView.setHeadOrientation(0f,0f,0f); }
                invalidate(); return true;
            }
            return super.onKeyDown(keyCode,event);
        }
    }
}
