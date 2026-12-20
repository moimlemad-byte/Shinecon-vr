package com.shinecon.vr;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class VrRenderer implements GLSurfaceView.Renderer {
    private volatile float yaw, pitch, roll;
    private int width, height;

    public void setHeadOrientation(float y, float p, float r) {
        yaw = y; pitch = p; roll = r;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = w; height = h;
        GLES20.glViewport(0, 0, w, h);
    }

    @Override public void onDrawFrame(GL10 gl) {
        if (width <= 0 || height <= 0) return;
        int half = width / 2;
        drawEye(0, half, -0.018f);
        drawEye(half, width - half, 0.018f);
    }

    private void drawEye(int x, int w, float eyeOffset) {
        GLES20.glViewport(x, 0, w, height);
        float sky = clamp(0.20f + (float)Math.sin(yaw + eyeOffset) * 0.07f, 0.08f, 0.45f);
        float horizon = clamp(0.30f + (float)Math.sin(pitch) * 0.12f, 0.12f, 0.55f);
        GLES20.glClearColor(sky * 0.55f, sky * 0.78f, sky, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        // Prototype horizon band, deliberately simple and low-cost.
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
        int bandHeight = Math.max(1, (int)(height * horizon));
        GLES20.glScissor(x, 0, w, bandHeight);
        GLES20.glClearColor(0.035f, 0.12f, 0.09f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
    }

    private float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
