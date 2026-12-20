package com.shinecon.vr;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class VrRenderer implements GLSurfaceView.Renderer {
    private volatile float yaw, pitch, roll;
    private volatile int environment = 0;
    private int width, height;

    public void setEnvironment(int value) { environment = Math.max(0, Math.min(3, value)); }

    public void setHeadOrientation(float y, float p, float r) {
        yaw = y; pitch = p; roll = r;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = w;
        height = h;
        GLES20.glViewport(0, 0, w, h);
    }

    @Override public void onDrawFrame(GL10 gl) {
        if (width <= 0 || height <= 0) return;
        int half = width / 2;
        drawEye(0, half, -0.018f);
        drawEye(half, width - half, 0.018f);
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
    }

    private void drawEye(int x, int w, float eyeOffset) {
        // glClear ignores the viewport. Scissor to the current eye first,
        // otherwise drawing the second eye erases the first one.
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
        GLES20.glScissor(x, 0, w, height);

        float sky = clamp(0.20f + (float)Math.sin(yaw + eyeOffset) * 0.07f, 0.08f, 0.45f);
        float horizon = clamp(0.30f + (float)Math.sin(pitch) * 0.12f, 0.12f, 0.55f);

        float red=sky*.55f, green=sky*.78f, blue=sky;
        if(environment==0){ red*=.55f; green*=.85f; }
        else if(environment==1){ red*=1.35f; green*=.85f; blue*=.62f; }
        else if(environment==2){ red*=.55f; green*=1.08f; blue=Math.min(1f,blue*1.35f); }
        else { red*=.82f; green*=.92f; blue*=1.12f; }
        GLES20.glClearColor(clamp(red,0f,1f),clamp(green,0f,1f),clamp(blue,0f,1f),1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        int bandHeight = Math.max(1, (int)(height * horizon));
        GLES20.glScissor(x, 0, w, bandHeight);
        if(environment==0) GLES20.glClearColor(0.025f,0.09f,0.065f,1f);
        else if(environment==1) GLES20.glClearColor(0.16f,0.095f,0.045f,1f);
        else if(environment==2) GLES20.glClearColor(0.06f,0.28f,0.36f,1f);
        else GLES20.glClearColor(0.22f,0.27f,0.31f,1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
    }

    private float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
