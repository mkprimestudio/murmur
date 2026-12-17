package app.murmur;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Murmur — trim a WAV file on the phone and save the cut.
 *
 * No INTERNET permission, no analytics, nothing kept: the file is read through
 * the system picker, trimmed in memory, and written where the user chooses.
 */
public class MainActivity extends Activity {

    private static final int REQUEST_OPEN = 3001;
    private static final int REQUEST_SAVE = 3002;
    private static final int MAX_DATA_BYTES = 32 * 1024 * 1024;

    private WaveformView waveform;
    private TextView nameView;
    private TextView statusView;
    private TextView rangeView;
    private SeekBar startBar;
    private SeekBar endBar;
    private Button saveButton;

    private WavFile audio;
    private String fileName = "clip";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFBFAF7);
        root.setPadding(dp(16), dp(18), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Murmur");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF16202A);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Trim a WAV file on this phone. Nothing is uploaded, nothing is kept.");
        subtitle.setTextSize(13);
        subtitle.setTextColor(0xFF6B6F76);
        root.addView(subtitle);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(10), 0, 0);
        buttons.addView(button("Open", new View.OnClickListener() {
            @Override public void onClick(View v) { openFile(); }
        }));
        buttons.addView(button("Keep all", new View.OnClickListener() {
            @Override public void onClick(View v) { selectAll(); }
        }));
        saveButton = button("Save cut", new View.OnClickListener() {
            @Override public void onClick(View v) { saveCut(); }
        });
        buttons.addView(saveButton);
        root.addView(buttons);

        nameView = new TextView(this);
        nameView.setText("No file open");
        nameView.setTextSize(12);
        nameView.setTextColor(0xFF16202A);
        nameView.setPadding(0, dp(10), 0, 0);
        root.addView(nameView);

        statusView = new TextView(this);
        statusView.setText("Open a .wav file to start.");
        statusView.setTextSize(11);
        statusView.setTextColor(0xFF8A8F96);
        root.addView(statusView);

        waveform = new WaveformView(this);
        waveform.setBackgroundColor(0xFFF1EEE6);
        LinearLayout.LayoutParams waveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(160));
        waveParams.topMargin = dp(10);
        waveParams.bottomMargin = dp(10);
        root.addView(waveform, waveParams);

        rangeView = new TextView(this);
        rangeView.setTextSize(13);
        rangeView.setTextColor(0xFF16202A);
        rangeView.setText("Selection: —");
        root.addView(rangeView);

        startBar = new SeekBar(this);
        endBar = new SeekBar(this);
        startBar.setMax(1000);
        endBar.setMax(1000);
        root.addView(slider("Start", startBar));
        root.addView(slider("End", endBar));

        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) updateSelectionFromBars();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        };
        startBar.setOnSeekBarChangeListener(listener);
        endBar.setOnSeekBarChangeListener(listener);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFFBFAF7);
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private Button button(String caption, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(caption);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.rightMargin = dp(6);
        button.setLayoutParams(params);
        return button;
    }

    private View slider(String caption, SeekBar bar) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(4), 0, 0);
        TextView label = new TextView(this);
        label.setText(caption);
        label.setTextSize(12);
        label.setTextColor(0xFF16202A);
        box.addView(label);
        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private void openFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQUEST_OPEN);
        } catch (Exception e) {
            toast("No file picker available");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_OPEN) {
            try {
                byte[] bytes = readAll(uri);
                WavFile parsed = WavFile.parse(bytes);
                fileName = nameOf(uri);
                showAudio(fileName, parsed);
            } catch (IllegalArgumentException e) {
                statusView.setText("Murmur reads .wav files (PCM or float). That file is not one.");
            } catch (Exception e) {
                statusView.setText("Could not read that file.");
            }
        } else if (requestCode == REQUEST_SAVE) {
            try {
                writeCut(uri);
                statusView.setText("Saved the cut where you chose.");
            } catch (Exception e) {
                statusView.setText("Saving failed: " + e.getClass().getSimpleName());
            }
        }
    }

    private String nameOf(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name != null && name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
        if (name != null && name.contains(":")) name = name.substring(name.lastIndexOf(':') + 1);
        return name == null ? "clip" : name;
    }

    private byte[] readAll(Uri uri) throws Exception {
        InputStream input = getContentResolver().openInputStream(uri);
        if (input == null) throw new IllegalStateException("no stream");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        int total = 0;
        try {
            while ((read = input.read(chunk)) > 0) {
                total += read;
                if (total > MAX_DATA_BYTES) throw new IllegalStateException("too large");
                buffer.write(chunk, 0, read);
            }
        } finally {
            input.close();
        }
        return buffer.toByteArray();
    }

    /** Package-private so the Robolectric test can drive the screen without a file picker. */
    void showAudio(String displayName, WavFile parsed) {
        audio = parsed;
        int frames = parsed.frames();
        nameView.setText(displayName + "  \u00b7  " + parsed.channels + " ch  \u00b7  "
                + parsed.sampleRate + " Hz  \u00b7  " + parsed.bitsPerSample + " bit");
        statusView.setText("Length " + time(parsed.durationSeconds()) + ". Drag the handles, then save.");
        startBar.setMax(Math.max(1, frames - 1));
        endBar.setMax(Math.max(1, frames - 1));
        startBar.setProgress(0);
        endBar.setProgress(Math.max(1, frames - 1));
        saveButton.setEnabled(true);
        updateSelection();
    }

    private void selectAll() {
        if (audio == null) return;
        startBar.setProgress(0);
        endBar.setProgress(Math.max(1, audio.frames() - 1));
        updateSelection();
    }

    private void updateSelectionFromBars() {
        if (audio == null) return;
        if (startBar.getProgress() >= endBar.getProgress()) {
            endBar.setProgress(Math.min(endBar.getMax(), startBar.getProgress() + 1));
        }
        updateSelection();
    }

    private void updateSelection() {
        if (audio == null) return;
        int start = startBar.getProgress();
        int end = endBar.getProgress();
        waveform.setAudio(audio.samples, audio.channels, start, end);
        double seconds = (double) (end - start) / audio.sampleRate;
        rangeView.setText("Selection: " + time(seconds) + " of " + time(audio.durationSeconds())
                + "  \u00b7  frames " + start + "\u2013" + end);
    }

    private String time(double seconds) {
        int total = (int) Math.round(seconds * 1000);
        int minutes = total / 60000;
        int secs = (total % 60000) / 1000;
        int millis = total % 1000;
        return String.format(Locale.US, "%d:%02d.%03d", minutes, secs, millis);
    }

    private void saveCut() {
        if (audio == null) {
            toast("Open a file first");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/wav");
        String base = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        intent.putExtra(Intent.EXTRA_TITLE, base + "-cut.wav");
        try {
            startActivityForResult(intent, REQUEST_SAVE);
        } catch (Exception e) {
            toast("No save dialog available");
        }
    }

    private void writeCut(Uri target) throws Exception {
        int start = startBar.getProgress();
        int end = endBar.getProgress();
        float[] kept = WavFile.slice(audio.samples, audio.channels, start, end);
        byte[] wav = WavFile.toWav16(kept, audio.sampleRate, audio.channels);
        OutputStream stream = getContentResolver().openOutputStream(target);
        if (stream == null) throw new IllegalStateException("no stream");
        try {
            stream.write(wav);
        } finally {
            stream.close();
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
