package com.shinecon.vr;

import android.content.Context;
import android.opengl.GLSurfaceView;

public class VrView extends GLSurfaceView {
    private final VrRenderer renderer;

    public VrView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        renderer = new VrRenderer();
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }

    public void setEnvironment(int value) { renderer.setEnvironment(value); }

    public void setHeadOrientation(float yaw, float pitch, float roll) {
        renderer.setHeadOrientation(yaw, pitch, roll);
    }
}
