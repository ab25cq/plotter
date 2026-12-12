package com.ab25cq.plotter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;

import java.io.IOException;

@SuppressWarnings("deprecation")
final class CameraPreview extends FrameLayout implements TextureView.SurfaceTextureListener {
    interface Listener {
        void cameraReady(boolean ready);
        void cameraUnavailable();
        void guideAdjustmentStarted();
        boolean shouldReadFrame();
        void readFrame(byte[] luma, int width, int height);
    }

    private final TextureView texture;
    private final Guide guide;
    private final Listener listener;
    private Camera camera;
    private boolean enabled;
    private boolean front;
    private int width;
    private int height;
    private int rotation;
    private float drawnWidth;
    private float drawnHeight;

    CameraPreview(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setBackgroundColor(Color.rgb(12, 18, 26));
        texture = new TextureView(context);
        addView(texture, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        texture.setSurfaceTextureListener(this);
        guide = new Guide(context);
        addView(guide, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void setEnabledForCamera(boolean enabled) {
        this.enabled = enabled;
        if (enabled && texture.isAvailable()) {
            open(texture.getSurfaceTexture());
        } else if (!enabled) {
            release();
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int viewWidth, int viewHeight) {
        if (enabled) {
            open(surface);
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int viewWidth, int viewHeight) {
        updateTransform();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        release();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) {}

    private void open(SurfaceTexture surface) {
        if (camera != null) {
            return;
        }
        try {
            Camera.CameraInfo info = new Camera.CameraInfo();
            int id = chooseCamera(info);
            front = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT;
            camera = Camera.open(id);
            int degrees = switch (getDisplay().getRotation()) {
                case Surface.ROTATION_90 -> 90;
                case Surface.ROTATION_180 -> 180;
                case Surface.ROTATION_270 -> 270;
                default -> 0;
            };
            rotation = front ? (info.orientation + degrees) % 360
                    : (info.orientation - degrees + 360) % 360;
            camera.setDisplayOrientation(front ? (360 - rotation) % 360 : rotation);

            Camera.Parameters parameters = camera.getParameters();
            Camera.Size size = chooseSize(parameters);
            parameters.setPreviewSize(size.width, size.height);
            parameters.setPreviewFormat(ImageFormat.NV21);
            if (parameters.getSupportedFocusModes() != null
                    && parameters.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                parameters.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(parameters);
            width = size.width;
            height = size.height;
            camera.setPreviewTexture(surface);
            updateTransform();
            camera.setErrorCallback((error, source) -> {
                if (source == camera) {
                    release();
                    listener.cameraUnavailable();
                }
            });

            int bufferSize = width * height * ImageFormat.getBitsPerPixel(ImageFormat.NV21) / 8;
            camera.setPreviewCallbackWithBuffer(this::onFrame);
            camera.addCallbackBuffer(new byte[bufferSize]);
            camera.addCallbackBuffer(new byte[bufferSize]);
            camera.startPreview();
            listener.cameraReady(true);
        } catch (RuntimeException | IOException error) {
            android.util.Log.w("Plotter", "Camera preview unavailable", error);
            release();
            listener.cameraUnavailable();
        }
    }

    private static int chooseCamera(Camera.CameraInfo info) throws IOException {
        if (Camera.getNumberOfCameras() == 0) {
            throw new IOException("No cameras available");
        }
        for (int id = 0; id < Camera.getNumberOfCameras(); id++) {
            Camera.getCameraInfo(id, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) {
                return id;
            }
        }
        Camera.getCameraInfo(0, info);
        return 0;
    }

    private static Camera.Size chooseSize(Camera.Parameters parameters) {
        Camera.Size best = parameters.getPreviewSize();
        int bestDistance = Integer.MAX_VALUE;
        for (Camera.Size size : parameters.getSupportedPreviewSizes()) {
            int distance = Math.abs(size.width - 1280) + Math.abs(size.height - 720);
            if (distance < bestDistance) {
                best = size;
                bestDistance = distance;
            }
        }
        return best;
    }

    private void release() {
        if (camera != null) {
            camera.setPreviewCallbackWithBuffer(null);
            camera.release();
            camera = null;
        }
        listener.cameraReady(false);
    }

    private int rotatedWidth() {
        return rotation % 180 == 0 ? width : height;
    }

    private int rotatedHeight() {
        return rotation % 180 == 0 ? height : width;
    }

    private void updateTransform() {
        int viewWidth = texture.getWidth();
        int viewHeight = texture.getHeight();
        if (width == 0 || viewWidth == 0 || viewHeight == 0) {
            return;
        }
        float scale = Math.max((float) viewWidth / rotatedWidth(), (float) viewHeight / rotatedHeight());
        drawnWidth = scale * rotatedWidth();
        drawnHeight = scale * rotatedHeight();
        Matrix matrix = new Matrix();
        matrix.setScale(drawnWidth / viewWidth, drawnHeight / viewHeight, viewWidth / 2f, viewHeight / 2f);
        texture.setTransform(matrix);
    }

    private void onFrame(byte[] data, Camera source) {
        if (source != camera || data == null) {
            return;
        }
        try {
            if (!guide.dragging && drawnWidth > 0 && drawnHeight > 0 && listener.shouldReadFrame()) {
                copyGuide(data);
            }
        } finally {
            if (source == camera) {
                source.addCallbackBuffer(data);
            }
        }
    }

    private void copyGuide(byte[] data) {
        RectF box = guide.box();
        int rotatedWidth = rotatedWidth();
        int rotatedHeight = rotatedHeight();
        float marginX = (drawnWidth - getWidth()) / 2f;
        float marginY = (drawnHeight - getHeight()) / 2f;
        int left = Math.max(0, (int) ((box.left + marginX) * rotatedWidth / drawnWidth));
        int top = Math.max(0, (int) ((box.top + marginY) * rotatedHeight / drawnHeight));
        int right = Math.min(rotatedWidth, (int) ((box.right + marginX) * rotatedWidth / drawnWidth));
        int bottom = Math.min(rotatedHeight, (int) ((box.bottom + marginY) * rotatedHeight / drawnHeight));
        int cropWidth = right - left;
        int cropHeight = bottom - top;
        if (cropWidth <= 0 || cropHeight <= 0) {
            return;
        }
        byte[] crop = new byte[cropWidth * cropHeight];
        for (int y = 0; y < cropHeight; y++) {
            int ry = top + y;
            for (int x = 0; x < cropWidth; x++) {
                // The preview mirrors the front camera, but OCR needs unmirrored digits.
                int rx = (front ? rotatedWidth - right : left) + x;
                int index = switch (rotation) {
                    case 90 -> (height - 1 - rx) * width + ry;
                    case 180 -> (height - 1 - ry) * width + width - 1 - rx;
                    case 270 -> rx * width + width - 1 - ry;
                    default -> ry * width + rx;
                };
                crop[y * cropWidth + x] = data[index];
            }
        }
        listener.readFrame(crop, cropWidth, cropHeight);
    }

    private final class Guide extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GuideBounds bounds = new GuideBounds();
        private boolean dragging;

        Guide(Context context) {
            super(context);
        }

        RectF box() {
            return new RectF(bounds.left, bounds.top, bounds.right, bounds.bottom);
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            dragging = false;
            bounds.layout(width, height, dp(1));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (!bounds.begin(x, y, dp(22))) return false;
                    dragging = true;
                    listener.guideAdjustmentStarted();
                    break;
                case MotionEvent.ACTION_MOVE:
                case MotionEvent.ACTION_UP:
                    if (!dragging) return true;
                    bounds.drag(x, y);
                    dragging = event.getActionMasked() == MotionEvent.ACTION_MOVE;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    break;
                default:
                    return true;
            }
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            RectF box = box();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x7A081018);
            canvas.drawRect(0, 0, getWidth(), box.top, paint);
            canvas.drawRect(0, box.bottom, getWidth(), getHeight(), paint);
            canvas.drawRect(0, box.top, box.left, box.bottom, paint);
            canvas.drawRect(box.right, box.top, getWidth(), box.bottom, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xFF7AE4CF);
            canvas.drawRect(box, paint);
            paint.setStyle(Paint.Style.FILL);
            float radius = dp(dragging ? 7 : 5);
            canvas.drawCircle(box.left, box.top, radius, paint);
            canvas.drawCircle(box.right, box.top, radius, paint);
            canvas.drawCircle(box.left, box.bottom, radius, paint);
            canvas.drawCircle(box.right, box.bottom, radius, paint);
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }
    }
}
