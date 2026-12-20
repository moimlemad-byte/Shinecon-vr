package com.shinecon.vr;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class VrRenderer implements GLSurfaceView.Renderer {
    private volatile float yaw, pitch, roll;
    private volatile int environment = 0;
    private int program, posHandle, yawHandle, pitchHandle, eyeHandle, envHandle;
    private FloatBuffer vertices;
    private static final String VERTEX =
        "attribute vec2 aPosition; varying vec2 vUv; void main(){ vUv=aPosition*0.5+0.5; gl_Position=vec4(aPosition,0.0,1.0); }";
    private static final String FRAGMENT =
        "precision highp float; varying vec2 vUv; uniform float uYaw; uniform float uPitch; uniform float uEye; uniform int uEnv;"+
        "float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}"+
        "float star(vec2 p){vec2 g=floor(p*vec2(180.0,70.0));float h=hash(g);vec2 f=fract(p*vec2(180.0,70.0))-0.5;return step(0.9975,h)*smoothstep(0.20,0.0,length(f));}"+
        "float ridge(float x){return 0.18+0.10*sin(x*3.1)+0.055*sin(x*7.3+1.4)+0.025*sin(x*15.0);}"+
        "void main(){"+
        "float lon=(vUv.x-0.5)*6.2831853+uYaw+uEye; float lat=(vUv.y-0.5)*3.1415926+uPitch;"+
        "float x=lon; float y=lat; float horizon=-0.04; vec3 skyA; vec3 skyB; vec3 ground;"+
        "if(uEnv==0){skyA=vec3(0.008,0.018,0.055);skyB=vec3(0.035,0.12,0.13);ground=vec3(0.012,0.055,0.035);}"+
        "else if(uEnv==1){skyA=vec3(0.025,0.045,0.11);skyB=vec3(0.42,0.19,0.09);ground=vec3(0.10,0.065,0.035);}"+
        "else if(uEnv==2){skyA=vec3(0.10,0.38,0.70);skyB=vec3(0.58,0.78,0.86);ground=vec3(0.02,0.32,0.42);}"+
        "else{skyA=vec3(0.12,0.24,0.38);skyB=vec3(0.62,0.70,0.73);ground=vec3(0.28,0.34,0.37);}"+
        "float skyMix=smoothstep(-0.10,0.85,y);vec3 col=mix(ground,mix(skyB,skyA,skyMix),step(horizon,y));"+
        "if(y>horizon){float glow=exp(-abs(y-horizon)*7.0);col+=skyB*glow*0.22;}"+
        "if(uEnv==0 || uEnv==1){float s=star(vec2(fract(x/6.2831853+0.5),y/3.1415926+0.5));col+=vec3(0.75,0.85,1.0)*s*(uEnv==0?1.0:0.35);"+
        "float moon=1.0-smoothstep(0.035,0.045,length(vec2(x-1.8,y-0.48))); if(uEnv==0) col=mix(col,vec3(0.82,0.88,0.82),moon);}"+
        "if(uEnv==2){float sun=1.0-smoothstep(0.07,0.085,length(vec2(x-1.0,y-0.52)));col=mix(col,vec3(1.0,0.88,0.62),sun);}"+
        "float r1=ridge(x); float r2=ridge(x+1.7)*0.72-0.06;"+
        "if(uEnv==3){if(y<r1) col=mix(col,vec3(0.32,0.39,0.43),0.95);if(y<r2) col=vec3(0.20,0.28,0.32);"+
        "float snow=step(r1-0.035,y)*step(y,r1+0.006);col=mix(col,vec3(0.82,0.86,0.86),snow);}"+
        "if(uEnv==2){float wave=0.012*sin(x*32.0+y*15.0)+0.006*sin(x*71.0-y*21.0);if(y<0.0)col=mix(vec3(0.015,0.30,0.43),vec3(0.48,0.72,0.72),smoothstep(-0.01,0.01,wave));"+
        "float sand=step(y,-0.19);col=mix(col,vec3(0.72,0.58,0.38),sand);}"+
        "if(uEnv==0){float treeX=abs(fract(x*5.0)-0.5);float trunk=step(treeX,0.018)*step(y,-0.02)*step(-0.72,y);float crown=step(abs(fract(x*5.0)-0.5),0.12)*step(y,-0.03)*step(-0.38,y);col=mix(col,vec3(0.018,0.045,0.032),max(trunk,crown));}"+
        "if(uEnv==1){float tent=step(abs(x-0.1),0.32)*step(y,-0.12)*step(-0.58,y);float slope=step(y,-0.12-abs(x-0.1)*1.25);col=mix(col,vec3(0.68,0.34,0.13),tent*slope);"+
        "float fire=1.0-smoothstep(0.015,0.11,length(vec2(x+0.55,y+0.28)));col+=vec3(1.0,0.28,0.035)*fire*0.9;}"+
        "gl_FragColor=vec4(col,1.0);}";
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        int vs=compile(GLES20.GL_VERTEX_SHADER,VERTEX), fs=compile(GLES20.GL_FRAGMENT_SHADER,FRAGMENT);
        program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);
        int[] ok=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);
        if(ok[0]==0){GLES20.glDeleteProgram(program);program=0;return;}
        posHandle=GLES20.glGetAttribLocation(program,"aPosition");yawHandle=GLES20.glGetUniformLocation(program,"uYaw");
        pitchHandle=GLES20.glGetUniformLocation(program,"uPitch");eyeHandle=GLES20.glGetUniformLocation(program,"uEye");envHandle=GLES20.glGetUniformLocation(program,"uEnv");
        float[] data={-1,-1,1,-1,-1,1,1,1};vertices=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();vertices.put(data).position(0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);GLES20.glDisable(GLES20.GL_CULL_FACE);
    }
    private int compile(int type,String source){int sh=GLES20.glCreateShader(type);GLES20.glShaderSource(sh,source);GLES20.glCompileShader(sh);int[] ok=new int[1];GLES20.glGetShaderiv(sh,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteShader(sh);return 0;}return sh;}
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){GLES20.glViewport(0,0,w,h);}
    @Override public void onDrawFrame(GL10 gl){if(program==0)return;GLES20.glUseProgram(program);vertices.position(0);GLES20.glEnableVertexAttribArray(posHandle);GLES20.glVertexAttribPointer(posHandle,2,GLES20.GL_FLOAT,false,0,vertices);
        int half=GLES20.GL_VIEWPORT; // viewport is set per eye below
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT,new int[4],0);
        int[] vp=new int[4];GLES20.glGetIntegerv(GLES20.GL_VIEWPORT,vp,0);int width=vp[2],height=vp[3];int eyeW=width/2;
        drawEye(0,eyeW,-0.012f,height);drawEye(eyeW,width-eyeW,0.012f,height);GLES20.glDisableVertexAttribArray(posHandle);
    }
    private void drawEye(int x,int w,float eye,int h){GLES20.glViewport(x,0,w,h);GLES20.glUniform1f(yawHandle,yaw);GLES20.glUniform1f(pitchHandle,pitch);GLES20.glUniform1f(eyeHandle,eye);GLES20.glUniform1i(envHandle,environment);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);}
    public void setEnvironment(int value){environment=Math.max(0,Math.min(3,value));}
    public void setHeadOrientation(float y,float p,float r){yaw=y;pitch=p;roll=r;}
}
