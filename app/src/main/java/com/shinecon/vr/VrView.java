package com.shinecon.vr;
import android.content.Context;
import android.opengl.GLSurfaceView;
public class VrView extends GLSurfaceView {
 private final VrRenderer renderer;
 public VrView(Context context){super(context);setEGLContextClientVersion(2);renderer=new VrRenderer();setRenderer(renderer);setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);}
 public void setEnvironment(int v){renderer.setEnvironment(v);}
 public void setHeadOrientation(float y,float p,float r){renderer.setHeadOrientation(y,p,r);}
 public void setScreenVisible(boolean v){renderer.setScreenVisible(v);}
 public void setStereoMode(boolean v){renderer.setStereoMode(v);}
 public void setScreenScale(float v){renderer.setScreenScale(v);}
 public void setCurvedScreen(boolean v){renderer.setCurvedScreen(v);}
 public void setEffectsEnabled(boolean v){renderer.setEffectsEnabled(v);}
 public void setWeatherMode(int v){renderer.setWeatherMode(v);}
 public void setSecondScreen(boolean v){renderer.setSecondScreen(v);}
 public void setScreenAspect(float v){renderer.setScreenAspect(v);}
 public void setScreenOffset(float x,float y){renderer.setScreenOffset(x,y);}
 public void setRenderQuality(int q){renderer.setRenderQuality(q);}
}