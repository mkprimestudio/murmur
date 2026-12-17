package app.murmur;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.android.controller.ActivityController;

import java.io.FileOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenshotTest {

    private MainActivity start() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity activity = controller.get();
        activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        controller.setup();
        return activity;
    }

    /** A synthetic 3-second mono voice-ish clip: sine burst, pause, louder sweep. */
    private WavFile sampleAudio() {
        int rate = 16000;
        int frames = rate * 3;
        float[] samples = new float[frames];
        for (int i = 0; i < frames; i++) {
            double t = (double) i / rate;
            double envelope;
            if (t < 0.9) envelope = 0.35 * Math.sin(Math.PI * t / 0.9);
            else if (t < 1.5) envelope = 0.02;
            else envelope = 0.7 * Math.sin(Math.PI * (t - 1.5) / 1.5);
            samples[i] = (float) (envelope * Math.sin(2 * Math.PI * (220 + 120 * t) * t));
        }
        return new WavFile(rate, 1, 16, 1, samples);
    }

    private Bitmap render(MainActivity activity, int width, int height, String path) throws Exception {
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        root.draw(canvas);
        FileOutputStream out = new FileOutputStream(path);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        return bitmap;
    }

    @Test
    public void emptyStateRenders() throws Exception {
        MainActivity activity = start();
        assertNotNull(activity);
        Bitmap bitmap = render(activity, 1080, 1920, "/tmp/murmur-empty.png");
        assertEquals(1080, bitmap.getWidth());
        System.out.println("EMPTY_SCREENSHOT_WRITTEN");
    }

    @Test
    public void audioStateRenders() throws Exception {
        MainActivity activity = start();
        activity.showAudio("memo.wav", sampleAudio());
        Bitmap bitmap = render(activity, 1080, 1920, "/tmp/murmur-audio.png");
        assertEquals(1080, bitmap.getWidth());
        System.out.println("AUDIO_SCREENSHOT_WRITTEN");
    }
}
