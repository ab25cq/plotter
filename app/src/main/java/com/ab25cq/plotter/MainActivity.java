package com.ab25cq.plotter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity implements CameraPreview.Listener {
    private static final int BACKGROUND = 0xFF10151E;
    private static final int PANEL = 0xFF1A2330;
    private static final int TEXT = 0xFFF0FAFF;
    private static final int MUTED = 0xFFA7B7C8;
    private static final int ACCENT = 0xFF7AE4CF;
    private static final int CAMERA_PERMISSION = 1;
    private static final int CREATE_CSV = 2;
    private static final long FRAME_SPACING_MILLIS = 90;
    private static final long SAMPLE_WINDOW_MILLIS = 550;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private NumberReader numberReader;
    private ReadingStore store;
    private SharedPreferences preferences;
    private CameraPreview preview;
    private TextView latestValue;
    private TextView readingCount;
    private TextView status;
    private EditText interval;
    private Button startStop;
    private Button export;
    private Button clear;
    private Button cameraPermission;
    private boolean ready;
    private boolean running;
    private boolean includeText;
    private boolean busy;
    private boolean exporting;
    private int runId;
    private long intervalMillis;
    private long nextSample;
    private long nextFrame;
    private long sampleExpires;
    private long sampleTimestamp;
    private int sampleFrames;
    private long count;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("plotter", MODE_PRIVATE);
        store = new ReadingStore(getApplicationContext());
        buildUi();
        refreshReadings();
        updateButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCameraPermission();
    }

    @Override
    protected void onPause() {
        stopRecording();
        preview.setEnabledForCamera(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        worker.execute(() -> {
            try {
                if (numberReader != null) {
                    numberReader.close();
                }
            } finally {
                store.close();
            }
        });
        worker.shutdown();
        super.onDestroy();
    }

    private void buildUi() {
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout root = vertical();
        root.setBackgroundColor(BACKGROUND);
        root.setFocusableInTouchMode(true);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                view.setPadding(safe.left + dp(16), safe.top + dp(8), safe.right + dp(16), safe.bottom + dp(10));
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft() + dp(16), insets.getSystemWindowInsetTop() + dp(8),
                        insets.getSystemWindowInsetRight() + dp(16), insets.getSystemWindowInsetBottom() + dp(10));
            }
            return insets;
        });

        TextView title = label(R.string.app_name, 25, TEXT);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Switch textMode = new Switch(this);
        textMode.setText(R.string.include_text);
        textMode.setTextColor(TEXT);
        textMode.setTextSize(14);
        textMode.setSwitchPadding(dp(8));
        textMode.setMinHeight(dp(48));
        includeText = preferences.getBoolean("includeText", false);
        textMode.setChecked(includeText);
        textMode.setOnCheckedChangeListener((button, checked) -> {
            includeText = checked;
            preferences.edit().putBoolean("includeText", checked).apply();
            if (running) {
                runId++;
                sampleExpires = 0;
                status.setText(checked ? R.string.recording_text : R.string.recording_numbers);
            }
        });
        header.addView(textMode);
        root.addView(header, withGap(4));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout cameraColumn = vertical();
        LinearLayout.LayoutParams cameraParams;
        if (landscape) {
            cameraParams = new LinearLayout.LayoutParams(0, -1, 1);
            cameraParams.setMarginEnd(dp(14));
        } else {
            cameraParams = new LinearLayout.LayoutParams(-1, 0, 1);
            cameraParams.bottomMargin = dp(12);
        }
        content.addView(cameraColumn, cameraParams);

        FrameLayout cameraFrame = new FrameLayout(this);
        cameraFrame.setBackground(rounded(PANEL, 16));
        cameraFrame.setClipToOutline(true);
        cameraColumn.addView(cameraFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        preview = new CameraPreview(this, this);
        cameraFrame.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        cameraPermission = action(R.string.allow_camera, true);
        cameraPermission.setOnClickListener(view -> {
            if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                updateCameraPermission();
            } else {
                requestCamera();
            }
        });
        cameraFrame.addView(cameraPermission, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        TextView hint = label(R.string.guide_hint, 13, MUTED);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(5);
        cameraColumn.addView(hint, hintParams);

        ScrollView controlsScroll = new ScrollView(this);
        int maxControlsHeight = dp(Math.max(165, getResources().getConfiguration().screenHeightDp / 2));
        LinearLayout.LayoutParams controlsParams = landscape
                ? new LinearLayout.LayoutParams(0, -1, 1)
                : new LinearLayout.LayoutParams(-1, -2);
        if (!landscape) {
            controlsScroll = new ScrollView(this) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    int limit = Math.min(maxControlsHeight, MeasureSpec.getSize(heightMeasureSpec));
                    super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST));
                }
            };
        }
        controlsScroll.setVerticalScrollBarEnabled(false);
        content.addView(controlsScroll, controlsParams);
        LinearLayout controls = vertical();
        controlsScroll.addView(controls, new ScrollView.LayoutParams(-1, -2));

        LinearLayout panel = vertical();
        panel.setBackground(rounded(PANEL, 16));
        panel.setPadding(dp(14), dp(9), dp(14), dp(9));
        controls.addView(panel, withGap(8));

        LinearLayout readingHeader = new LinearLayout(this);
        readingHeader.setGravity(Gravity.CENTER_VERTICAL);
        readingHeader.addView(label(R.string.latest_reading, 14, MUTED), new LinearLayout.LayoutParams(0, -2, 1));
        readingCount = label(R.string.empty_value, 14, ACCENT);
        readingHeader.addView(readingCount);
        panel.addView(readingHeader);
        latestValue = label(R.string.empty_value, 34, TEXT);
        latestValue.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        latestValue.setMaxLines(2);
        latestValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        latestValue.setAutoSizeTextTypeUniformWithConfiguration(14, 34, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        panel.addView(latestValue, new LinearLayout.LayoutParams(-1, dp(47)));
        status = label(R.string.starting_camera, 13, MUTED);
        panel.addView(status);

        LinearLayout intervalRow = new LinearLayout(this);
        intervalRow.setGravity(Gravity.CENTER_VERTICAL);
        intervalRow.addView(label(R.string.interval, 15, TEXT), new LinearLayout.LayoutParams(0, -2, 1));
        interval = new EditText(this);
        interval.setId(View.generateViewId());
        interval.setContentDescription(getString(R.string.interval_description));
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        interval.setSingleLine(true);
        interval.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        interval.setText(Integer.toString(preferences.getInt("interval", 5)));
        interval.setGravity(Gravity.CENTER);
        interval.setTextColor(TEXT);
        interval.setTextSize(18);
        intervalRow.addView(interval, new LinearLayout.LayoutParams(dp(72), dp(48)));
        intervalRow.addView(label(R.string.seconds, 15, MUTED));
        controls.addView(intervalRow, withGap(4));

        startStop = action(R.string.start_recording, true);
        startStop.setOnClickListener(view -> {
            if (running) {
                stopRecording();
            } else {
                startRecording();
            }
        });
        controls.addView(startStop, withGap(6));

        LinearLayout secondary = new LinearLayout(this);
        export = action(R.string.save_csv, false);
        export.setOnClickListener(view -> chooseCsvLocation());
        LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(0, -2, 1);
        exportParams.setMarginEnd(dp(8));
        secondary.addView(export, exportParams);
        clear = action(R.string.clear_readings, false);
        clear.setOnClickListener(view -> confirmClear());
        secondary.addView(clear, new LinearLayout.LayoutParams(0, -2, 1));
        controls.addView(secondary);
        setContentView(root);
        root.requestApplyInsets();
    }

    private void updateCameraPermission() {
        boolean granted = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        cameraPermission.setText(R.string.allow_camera);
        cameraPermission.setVisibility(granted ? View.GONE : View.VISIBLE);
        status.setText(granted ? R.string.starting_camera : R.string.camera_required);
        preview.setEnabledForCamera(granted);
        if (ready) {
            status.setText(R.string.ready);
        }
    }

    private void requestCamera() {
        if (preferences.getBoolean("askedCamera", false) && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } else {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_PERMISSION && results.length > 0) {
            preferences.edit().putBoolean("askedCamera", true).apply();
            updateCameraPermission();
        }
    }

    @Override
    public void cameraReady(boolean ready) {
        this.ready = ready;
        if (!ready && running) {
            stopRecording();
        }
        if (ready) {
            status.setText(R.string.ready);
        }
        updateButtons();
    }

    @Override
    public void cameraUnavailable() {
        cameraPermission.setText(R.string.retry_camera);
        cameraPermission.setVisibility(View.VISIBLE);
        status.setText(R.string.camera_unavailable);
    }

    private void startRecording() {
        if (!ready || exporting) {
            return;
        }
        int seconds;
        try {
            seconds = Integer.parseInt(interval.getText().toString());
            if (seconds < 1 || seconds > 3600) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException error) {
            interval.setError(getString(R.string.invalid_interval));
            return;
        }
        preferences.edit().putInt("interval", seconds).apply();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(interval.getWindowToken(), 0);
        interval.clearFocus();
        intervalMillis = seconds * 1000L;
        nextSample = SystemClock.elapsedRealtime();
        sampleExpires = 0;
        runId++;
        running = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        status.setText(includeText ? R.string.reading_text : R.string.reading_number);
        updateButtons();
    }

    private void stopRecording() {
        if (!running) {
            return;
        }
        running = false;
        runId++;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        status.setText(R.string.stopped);
        updateButtons();
    }

    @Override
    public void guideAdjustmentStarted() {
        // Discard any pending OCR result captured before the guide moved.
        runId++;
        sampleExpires = 0;
    }

    @Override
    public boolean shouldReadFrame() {
        long now = SystemClock.elapsedRealtime();
        return running && !busy && (now >= nextSample || (now < sampleExpires && now >= nextFrame));
    }

    @Override
    public void readFrame(byte[] luma, int width, int height) {
        long now = SystemClock.elapsedRealtime();
        if (now >= nextSample) {
            nextSample += ((now - nextSample) / intervalMillis + 1) * intervalMillis;
            sampleExpires = now + SAMPLE_WINDOW_MILLIS;
            sampleTimestamp = System.currentTimeMillis();
            sampleFrames = 0;
        } else if (now >= sampleExpires) {
            return;
        }
        nextFrame = now + FRAME_SPACING_MILLIS;
        int sampledRun = runId;
        boolean readText = includeText;
        busy = true;
        worker.execute(() -> recognizeFrame(sampledRun, luma, width, height, readText));
    }

    private void recognizeFrame(int sampledRun, byte[] luma, int width, int height, boolean readText) {
        try {
            if (numberReader == null) {
                numberReader = new NumberReader();
            }
            String result = numberReader.read(luma, width, height, readText);
            runOnUiThread(() -> finishReading(sampledRun, result));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            runOnUiThread(() -> recognitionFailed(sampledRun, error));
        } catch (ExecutionException | RuntimeException error) {
            runOnUiThread(() -> recognitionFailed(sampledRun, error));
        }
    }

    private void recognitionFailed(int sampledRun, Exception error) {
        android.util.Log.w("Plotter", "Text recognition failed", error);
        busy = false;
        if (!isDestroyed() && running && sampledRun == runId) {
            sampleExpires = 0;
            status.setText(R.string.recognition_error);
        }
    }

    private void finishReading(int sampledRun, String value) {
        busy = false;
        if (isDestroyed() || !running || sampledRun != runId) {
            return;
        }
        if (value == null) {
            sampleFrames++;
            if (sampleFrames == 3 || SystemClock.elapsedRealtime() >= sampleExpires) {
                sampleExpires = 0;
                status.setText(includeText ? R.string.no_text : R.string.no_number);
            }
            return;
        }
        sampleExpires = 0;
        try {
            store.add(sampleTimestamp, value);
            count++;
            showReading(value);
            status.setText(R.string.recording);
        } catch (android.database.sqlite.SQLiteException error) {
            stopRecording();
            status.setText(R.string.save_error);
        }
    }

    private void refreshReadings() {
        ReadingStore.Snapshot snapshot = store.snapshot();
        count = snapshot.count();
        showReading(snapshot.latest());
    }

    private void showReading(String value) {
        latestValue.setText(value == null ? getString(R.string.empty_value) : value);
        readingCount.setText(getString(R.string.reading_count, count));
    }

    private void updateButtons() {
        startStop.setEnabled(ready && !exporting);
        startStop.setText(running ? R.string.stop_recording : R.string.start_recording);
        interval.setEnabled(!running);
        export.setEnabled(!running && !exporting && count > 0);
        clear.setEnabled(!running && !exporting && count > 0);
    }

    private void chooseCsvLocation() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss"));
        intent.putExtra(Intent.EXTRA_TITLE, "Plotter-" + stamp + ".csv");
        try {
            startActivityForResult(intent, CREATE_CSV);
        } catch (android.content.ActivityNotFoundException error) {
            status.setText(R.string.location_error);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CREATE_CSV && resultCode == RESULT_OK && data != null && data.getData() != null) {
            exportCsv(data.getData());
        }
    }

    private void exportCsv(Uri destination) {
        exporting = true;
        updateButtons();
        worker.execute(() -> {
            boolean success;
            try (OutputStream stream = getContentResolver().openOutputStream(destination, "wt")) {
                if (stream == null) {
                    throw new IOException("Could not open the CSV destination");
                }
                try (OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                    store.writeCsv(writer);
                }
                success = true;
            } catch (IOException | RuntimeException error) {
                success = false;
            }
            int message = success ? R.string.csv_saved : R.string.csv_error;
            runOnUiThread(() -> {
                Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
                if (!isDestroyed()) {
                    exporting = false;
                    updateButtons();
                }
            });
        });
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_clear)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.clear, (dialog, which) -> {
                    store.clear();
                    refreshReadings();
                    updateButtons();
                })
                .show();
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams withGap(int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(gap);
        return params;
    }

    private TextView label(int title, int size, int color) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button action(int title, boolean primary) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setMinHeight(dp(46));
        button.setPadding(dp(12), dp(6), dp(12), dp(6));
        button.setTextColor(primary ? BACKGROUND : TEXT);
        android.content.res.ColorStateList ripple = android.content.res.ColorStateList.valueOf(0x396CAFA6);
        button.setBackground(new android.graphics.drawable.RippleDrawable(ripple,
                rounded(primary ? ACCENT : PANEL, 11), null));
        button.setStateListAnimator(null);
        android.animation.StateListAnimator opacity = new android.animation.StateListAnimator();
        opacity.addState(new int[]{-android.R.attr.state_enabled},
                android.animation.ObjectAnimator.ofFloat(button, View.ALPHA, 0.38f));
        opacity.addState(new int[]{}, android.animation.ObjectAnimator.ofFloat(button, View.ALPHA, 1f));
        button.setStateListAnimator(opacity);
        return button;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
