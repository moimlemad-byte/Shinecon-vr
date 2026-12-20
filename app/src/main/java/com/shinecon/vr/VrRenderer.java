package com.shinecon.vr;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class VrRenderer implements GLSurfaceView.Renderer {
    private volatile float yaw, pitch, roll, screenScale=1.0f, screenOffsetX=0.0f, screenOffsetY=0.0f;
    private volatile int environment=0;
    private volatile boolean screenVisible=true, effectsEnabled=true, curvedScreen=false, secondScreen=false, stereoMode=true;
    private volatile int weatherMode=1, renderQuality=1;
    private volatile float screenAspect=1.777f;
    private int surfaceWidth, surfaceHeight, program, posHandle, yawHandle, pitchHandle, eyeHandle, envHandle;
    private int timeHandle, effectsHandle, screenHandle, scaleHandle, curveHandle, secondHandle, aspectHandle, screenXHandle, screenYHandle;
    private FloatBuffer vertices;
    private long startTime;
    private static final String VERTEX =
        "attribute vec2 aPosition; varying vec2 vUv; void main(){vUv=aPosition*0.5+0.5;gl_Position=vec4(aPosition,0.0,1.0);}";
    private static final String FRAGMENT =
        "precision highp float; varying vec2 vUv; uniform float uYaw,uPitch,uEye,uTime,uScale,uAspect,uScreenX,uScreenY; uniform int uEnv,uEffects,uScreen,uCurve,uSecond;"+
        "float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}"+
        "float star(vec2 p){vec2 g=floor(p*vec2(180.0,70.0));float h=hash(g);vec2 f=fract(p*vec2(180.0,70.0))-0.5;return step(0.9975,h)*smoothstep(0.20,0.0,length(f))*(0.65+0.35*sin(uTime*1.7+h*8.0));}"+
        "float ridge(float x){return 0.18+0.10*sin(x*3.1)+0.055*sin(x*7.3+1.4)+0.025*sin(x*15.0);}"+
        "void main(){float lon=(vUv.x-0.5)*1.90+uYaw+uEye;float lat=(vUv.y-0.5)*1.25+uPitch;float x=lon,y=lat;float horizon=-0.04;vec3 skyA,skyB,ground;"+
        "if(uEnv==0){skyA=vec3(0.008,0.018,0.055);skyB=vec3(0.035,0.12,0.13);ground=vec3(0.012,0.055,0.035);}"+
        "else if(uEnv==1){skyA=vec3(0.025,0.045,0.11);skyB=vec3(0.42,0.19,0.09);ground=vec3(0.10,0.065,0.035);}"+
        "else if(uEnv==2){skyA=vec3(0.10,0.38,0.70);skyB=vec3(0.58,0.78,0.86);ground=vec3(0.02,0.32,0.42);}"+
        "else if(uEnv==3){skyA=vec3(0.12,0.24,0.38);skyB=vec3(0.62,0.70,0.73);ground=vec3(0.28,0.34,0.37);}else if(uEnv==4){skyA=vec3(0.025,0.045,0.10);skyB=vec3(0.20,0.24,0.32);ground=vec3(0.035,0.045,0.065);}else{skyA=vec3(0.002,0.004,0.025);skyB=vec3(0.025,0.045,0.13);ground=vec3(0.004,0.008,0.035);}"+
        "float skyMix=smoothstep(-0.10,0.85,y);vec3 col=mix(ground,mix(skyB,skyA,skyMix),step(horizon,y));"+
        "if(y>horizon){float glow=exp(-abs(y-horizon)*7.0);col+=skyB*glow*0.22;}"+
        "if(uEnv==0||uEnv==1||uEnv==5){float s=star(vec2(fract(x/6.2831853+0.5),y/3.1415926+0.5));col+=vec3(0.75,0.85,1.0)*s*(uEnv==0?1.0:0.35);float moon=1.0-smoothstep(0.035,0.045,length(vec2(x-1.8,y-0.48)));if(uEnv==0)col=mix(col,vec3(0.82,0.88,0.82),moon);}"+
        "if(uEnv==2){float sun=1.0-smoothstep(0.07,0.085,length(vec2(x-1.0,y-0.52)));col=mix(col,vec3(1.0,0.88,0.62),sun);}"+
        "float r1=ridge(x),r2=ridge(x+1.7)*0.72-0.06;"+
        "if(uEnv==3){if(y<r1)col=mix(col,vec3(0.32,0.39,0.43),0.95);if(y<r2)col=vec3(0.20,0.28,0.32);float snow=step(r1-0.035,y)*step(y,r1+0.006);col=mix(col,vec3(0.82,0.86,0.86),snow);}if(uEnv==4){float bx=abs(fract(x*2.2)-0.5);float bh=0.16+0.22*hash(vec2(floor(x*2.2),3.0));float building=step(bx,0.20)*step(y,-0.02)*step(-bh,y);col=mix(col,vec3(0.025,0.035,0.055),building);float win=step(bx,0.13)*step(y,-0.07)*step(-bh+0.03,y)*step(0.55,hash(floor(vec2(x*25.0,y*32.0))));col=mix(col,vec3(1.0,0.62,0.25),win*0.9);}if(uEnv==5){float planet=1.0-smoothstep(0.16,0.18,length(vec2(x+0.65,y-0.20)));col=mix(col,vec3(0.20,0.38,0.72),planet);float ring=1.0-smoothstep(0.012,0.025,abs(length(vec2((x+0.65)*1.4,y-0.20))-0.23));col=mix(col,vec3(0.55,0.68,0.82),ring*0.65);}"+
        "if(uEnv==2){float wave=0.012*sin(x*32.0+y*15.0+uTime*1.8)+0.006*sin(x*71.0-y*21.0-uTime*1.2);if(y<0.0)col=mix(vec3(0.015,0.30,0.43),vec3(0.48,0.72,0.72),smoothstep(-0.01,0.01,wave));float sand=step(y,-0.19);col=mix(col,vec3(0.72,0.58,0.38),sand);}"+
        "if(uEnv==0){float treeX=abs(fract(x*5.0)-0.5);float trunk=step(treeX,0.018)*step(y,-0.02)*step(-0.72,y);float crown=step(abs(fract(x*5.0)-0.5),0.12)*step(y,-0.03)*step(-0.38,y);col=mix(col,vec3(0.018,0.045,0.032),max(trunk,crown));}"+
        "if(uEnv==1){float tent=step(abs(x-0.1),0.32)*step(y,-0.12)*step(-0.58,y);float slope=step(y,-0.12-abs(x-0.1)*1.25);col=mix(col,vec3(0.68,0.34,0.13),tent*slope);float flicker=0.72+0.28*sin(uTime*13.0)+0.12*sin(uTime*23.0);float fire=1.0-smoothstep(0.015,0.11,length(vec2(x+0.55,y+0.28)));col+=vec3(1.0,0.28,0.035)*fire*flicker;}"+
        "if(uEffects==1){float rain=0.0;for(int i=0;i<3;i++){float xx=fract(x*22.0+float(i)*0.37+uTime*1.7);float yy=fract(y*8.0+float(i)*0.21-uTime*3.2);rain+=step(0.985,hash(floor(vec2(xx*30.0,yy*50.0))))*step(0.1,yy);}col=mix(col,vec3(0.60,0.75,0.84),clamp(rain*0.65,0.0,0.7));}"+
        "if(uEffects==2){float snow=0.0;for(int i=0;i<3;i++){vec2 q=vec2(x*18.0+sin(uTime*0.5+float(i))*0.3,y*9.0-uTime*(0.55+float(i)*0.12));vec2 f=fract(q+vec2(hash(vec2(float(i),1.0)),hash(vec2(float(i),2.0))))-0.5;snow+=smoothstep(0.045,0.0,length(f))*step(0.2,hash(floor(q)));}col+=vec3(0.82,0.90,1.0)*snow*0.85;}"+
        "if(uEffects==3){float fog=smoothstep(-0.55,0.28,y)*0.30;col=mix(col,vec3(0.58,0.67,0.68),fog*(0.75+0.18*sin(uTime*0.25+x*2.0)));}"+
        "if(uScreen==1){float sw=0.34*uScale;float sh=sw*0.56*1.777/max(uAspect,0.1);float bend=float(uCurve)*0.035*abs(x)/max(sw,0.01);float sy=y-uScreenY;float px1=x-uScreenX+0.48*float(uSecond);float px2=x-uScreenX-0.48;float in1=step(abs(px1),sw)*step(abs(sy-bend),sh);float in2=step(abs(px2),sw)*step(abs(sy-bend),sh)*float(uSecond);float inside=max(in1,in2);float lx=mix(px1,px2,step(in1,0.5));float edge=step(sw-0.012,abs(lx))+step(sh-0.012,abs(sy-bend));vec3 panel=vec3(0.018,0.027,0.040);float glow=1.0-smoothstep(0.0,0.035,length(vec2(lx,sy-bend)));panel+=vec3(0.012,0.025,0.032)*glow;col=mix(col,panel,inside);float bar=step(abs(y+sh*0.72),0.008)*step(abs(lx),sw*0.82)*inside;col=mix(col,vec3(0.12,0.58,0.53),bar);float play=step(abs(lx),0.025)*step(abs(y),0.045)*inside;col=mix(col,vec3(0.72,0.85,0.87),play*0.75);col=mix(col,vec3(0.12,0.60,0.55),clamp(edge,0.0,1.0)*inside*0.7);float progress=step(abs(y+sh*0.52),0.003)*step(abs(lx),sw*0.78)*inside;col=mix(col,vec3(0.34,0.48,0.52),progress);}"+
        "gl_FragColor=vec4(col,1.0);}";
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        int vs=compile(GLES20.GL_VERTEX_SHADER,VERTEX),fs=compile(GLES20.GL_FRAGMENT_SHADER,FRAGMENT);
        if(vs==0||fs==0)return;program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);
        int[] ok=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteProgram(program);program=0;return;}
        posHandle=GLES20.glGetAttribLocation(program,"aPosition");yawHandle=GLES20.glGetUniformLocation(program,"uYaw");pitchHandle=GLES20.glGetUniformLocation(program,"uPitch");eyeHandle=GLES20.glGetUniformLocation(program,"uEye");envHandle=GLES20.glGetUniformLocation(program,"uEnv");
        timeHandle=GLES20.glGetUniformLocation(program,"uTime");effectsHandle=GLES20.glGetUniformLocation(program,"uEffects");screenHandle=GLES20.glGetUniformLocation(program,"uScreen");scaleHandle=GLES20.glGetUniformLocation(program,"uScale");curveHandle=GLES20.glGetUniformLocation(program,"uCurve");secondHandle=GLES20.glGetUniformLocation(program,"uSecond");aspectHandle=GLES20.glGetUniformLocation(program,"uAspect");screenXHandle=GLES20.glGetUniformLocation(program,"uScreenX");screenYHandle=GLES20.glGetUniformLocation(program,"uScreenY");
        float[] data={-1,-1,1,-1,-1,1,1,1};vertices=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();vertices.put(data).position(0);startTime=System.nanoTime();
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);GLES20.glDisable(GLES20.GL_CULL_FACE);
    }
    private int compile(int type,String src){int sh=GLES20.glCreateShader(type);GLES20.glShaderSource(sh,src);GLES20.glCompileShader(sh);int[] ok=new int[1];GLES20.glGetShaderiv(sh,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteShader(sh);return 0;}return sh;}
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){surfaceWidth=w;surfaceHeight=h;GLES20.glViewport(0,0,w,h);}
    @Override public void onDrawFrame(GL10 gl){if(program==0)return;GLES20.glUseProgram(program);vertices.position(0);GLES20.glEnableVertexAttribArray(posHandle);GLES20.glVertexAttribPointer(posHandle,2,GLES20.GL_FLOAT,false,0,vertices);float t=(System.nanoTime()-startTime)/1.0e9f;
        GLES20.glUniform1f(timeHandle,t);GLES20.glUniform1i(effectsHandle,effectsEnabled && renderQuality>0?weatherMode:0);GLES20.glUniform1i(screenHandle,screenVisible?1:0);GLES20.glUniform1f(scaleHandle,screenScale);GLES20.glUniform1i(curveHandle,curvedScreen?1:0);GLES20.glUniform1i(secondHandle,secondScreen?1:0);GLES20.glUniform1f(aspectHandle,screenAspect);GLES20.glUniform1f(screenXHandle,screenOffsetX);GLES20.glUniform1f(screenYHandle,screenOffsetY);
        if(stereoMode) { int eyeW=surfaceWidth/2; drawEye(0,eyeW,-0.012f); drawEye(eyeW,surfaceWidth-eyeW,0.012f); }
        else { drawEye(0,surfaceWidth,0.0f); }
        GLES20.glDisableVertexAttribArray(posHandle);}
    private void drawEye(int x,int w,float eye){GLES20.glViewport(x,0,w,surfaceHeight);GLES20.glUniform1f(yawHandle,yaw);GLES20.glUniform1f(pitchHandle,pitch);GLES20.glUniform1f(eyeHandle,eye);GLES20.glUniform1i(envHandle,environment);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);}
    public void setEnvironment(int v){environment=Math.max(0,Math.min(5,v));}
    public void setHeadOrientation(float y,float p,float r){yaw=y;pitch=p;roll=r;}
    public void setScreenVisible(boolean v){screenVisible=v;}
    public void setStereoMode(boolean v){stereoMode=v;}
    public void setScreenScale(float v){screenScale=Math.max(0.65f,Math.min(1.45f,v));}
    public void setCurvedScreen(boolean v){curvedScreen=v;}
    public void setEffectsEnabled(boolean v){effectsEnabled=v;}
    public void setWeatherMode(int v){weatherMode=Math.max(0,Math.min(3,v));}
    public void setSecondScreen(boolean v){secondScreen=v;}
    public void setScreenAspect(float v){screenAspect=Math.max(1.2f,Math.min(2.5f,v));}
    public void setScreenOffset(float x,float y){screenOffsetX=Math.max(-0.55f,Math.min(0.55f,x));screenOffsetY=Math.max(-0.35f,Math.min(0.35f,y));}
    public void setRenderQuality(int q){renderQuality=Math.max(0,Math.min(2,q));}
}