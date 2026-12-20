package com.shinecon.vr;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import android.view.TextureView;
import java.util.Arrays;

public class CameraPreview extends TextureView implements TextureView.SurfaceTextureListener {
    private CameraDevice camera;
    private CameraCaptureSession session;
    private HandlerThread thread;
    private Handler handler;
    private boolean enabled = false;

    public CameraPreview(Context context) {
        super(context);
        setSurfaceTextureListener(this);
        setOpaque(true);
    }

    public void startCamera() {
        enabled = true;
        if (isAvailable()) openCamera();
    }

    public void stopCamera() {
        enabled = false;
        closeCamera();
    }

    private void openCamera() {
        if (!enabled || camera != null || getContext().checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        startThread();
        try {
            CameraManager manager = (CameraManager)getContext().getSystemService(Context.CAMERA_SERVICE);
            String selected = null;
            for (String id : manager.getCameraIdList()) {
                android.hardware.camera2.CameraCharacteristics c = manager.getCameraCharacteristics(id);
                Integer facing = c.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK) { selected = id; break; }
            }
            if (selected == null) return;
            manager.openCamera(selected, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice device) { camera = device; createPreview(); }
                @Override public void onDisconnected(CameraDevice device) { device.close(); camera = null; }
                @Override public void onError(CameraDevice device, int error) { device.close(); camera = null; }
            }, handler);
        } catch (Exception ignored) { }
    }

    private void createPreview() {
        if (camera == null || !isAvailable()) return;
        try {
            SurfaceTexture texture = getSurfaceTexture();
            texture.setDefaultBufferSize(Math.max(640, getWidth()), Math.max(480, getHeight()));
            Surface surface = new Surface(texture);
            CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            request.addTarget(surface);
            camera.createCaptureSession(Arrays.asList(surface), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession value) {
                    if (camera == null || !enabled) { value.close(); return; }
                    session = value;
                    try { request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO); session.setRepeatingRequest(request.build(), null, handler); }
                    catch (CameraAccessException ignored) { }
                }
                @Override public void onConfigureFailed(CameraCaptureSession value) { value.close(); }
            }, handler);
        } catch (Exception ignored) { }
    }

    private void closeCamera() {
        try { if (session != null) { session.close(); session = null; } if (camera != null) { camera.close(); camera = null; } }
        catch (Exception ignored) { }
        stopThread();
    }
    private void startThread() { if (thread == null) { thread = new HandlerThread("ShineconCamera"); thread.start(); handler = new Handler(thread.getLooper()); } }
    private void stopThread() { if (thread != null) { thread.quitSafely(); try { thread.join(); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); } thread = null; handler = null; } }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) { if (enabled) openCamera(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) { }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) { stopCamera(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) { }
}