package com.shinecon.vr;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

public class MainActivity extends Activity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private VrView vrView;
    private MenuOverlay menuOverlay;
    private final float[] rotationMatrix = new float[9];
    private final float[] orientation = new float[3];

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        FrameLayout root = new FrameLayout(this);
        vrView = new VrView(this);
        root.addView(vrView, new FrameLayout.LayoutParams(-1, -1));
        menuOverlay = new MenuOverlay();
        root.addView(menuOverlay, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        vrView.onResume();
        if (rotationSensor != null) sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (vrView != null) vrView.onPause();
        super.onPause();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.getOrientation(rotationMatrix, orientation);
        vrView.setHeadOrientation(orientation[0], orientation[1], orientation[2]);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private final class MenuOverlay extends View {
        private final Paint p = new Paint(3);
        private final String[] tabs = {"البيئات", "تطبيقاتي", "الشاشة", "التحكم", "الإعدادات"};
        private int selected = 0;
        private boolean visible = true;
        private float panelTop, panelBottom, panelLeft, panelRight;

        MenuOverlay() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float half = getWidth() / 2f;
            drawEyeMenu(canvas, 0, half);
            drawEyeMenu(canvas, half, getWidth());
        }

        private void drawEyeMenu(Canvas c, float left, float right) {
            float w = right - left;
            float cx = (left + right) / 2f;
            float top = getHeight() * 0.25f;
            float panelW = w * 0.82f;
            float panelH = getHeight() * 0.50f;
            panelLeft = cx - panelW / 2f; panelRight = cx + panelW / 2f;
            panelTop = top; panelBottom = top + panelH;

            if (!visible) {
                p.setColor(0xCC14212B); c.drawRoundRect(new RectF(cx-w*.13f,getHeight()*.82f,cx+w*.13f,getHeight()*.91f),18,18,p);
                p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.max(16,w*.035f));
                c.drawText("القائمة  ☰",cx,getHeight()*.875f,p); return;
            }

            p.setColor(0xE817222D); c.drawRoundRect(new RectF(panelLeft,top,panelRight,top+panelH),24,24,p);
            p.setColor(0xFF56C7B5); c.drawRoundRect(new RectF(panelLeft+12,top+12,panelRight-12,top+17),4,4,p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.max(18,w*.045f));
            c.drawText("SHINECON VR",cx,top+panelH*.17f,p);
            p.setTextSize(Math.max(12,w*.025f)); p.setColor(0xFFB8C7D2);
            c.drawText("اختر قسماً للمتابعة",cx,top+panelH*.27f,p);

            float gap = 7, itemH = (panelH*.48f - gap*4)/5f;
            float y = top + panelH*.34f;
            for (int i=0;i<tabs.length;i++) {
                float l=panelLeft+panelW*.07f, r=panelRight-panelW*.07f;
                RectF item = new RectF(l,y+i*(itemH+gap),r,y+i*(itemH+gap)+itemH);
                p.setColor(i==selected?0xFF246E69:0xFF293744);
                c.drawRoundRect(item,12,12,p);
                p.setColor(Color.WHITE); p.setTextSize(Math.max(13,w*.029f));
                c.drawText(tabs[i],cx,item.centerY()+p.getTextSize()*.34f,p);
            }
            p.setColor(0xFF9EABB6); p.setTextSize(Math.max(10,w*.021f));
            c.drawText("نسخة تجريبية • تحكم باللمس",cx,top+panelH*.93f,p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction()!=MotionEvent.ACTION_UP) return true;
            float x=e.getX(), y=e.getY(), half=getWidth()/2f;
            float localX=x<half?x:x-half, w=half, cx=w/2f;
            float top=getHeight()*.25f, panelH=getHeight()*.50f, panelW=w*.82f;
            float left=cx-panelW/2f;
            if (!visible) { visible=true; invalidate(); return true; }
            if (localX>=left && localX<=left+panelW && y>=top+panelH*.34f && y<=top+panelH*.82f) {
                float itemH=(panelH*.48f-28f)/5f;
                float index=(y-(top+panelH*.34f))/(itemH+7f);
                selected=Math.max(0,Math.min(4,(int)index));
            } else if (y>getHeight()*.90f) visible=false;
            invalidate(); return true;
        }
    }
}
