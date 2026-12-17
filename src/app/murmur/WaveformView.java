package app.murmur;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Draws a min/max envelope of the samples, with the kept range highlighted. */
public class WaveformView extends View {

    private final Paint keptPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint droppedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centrePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float[] samples = new float[0];
    private int channels = 1;
    private int startFrame = 0;
    private int endFrame = 0;
    private String emptyText = "Open a WAV file to see its shape";

    public WaveformView(Context context) {
        super(context);
        keptPaint.setColor(0xFF1F6F5C);
        droppedPaint.setColor(0xFFCFC8BA);
        centrePaint.setColor(0xFFE0DACB);
        centrePaint.setStrokeWidth(1f);
        textPaint.setColor(0xFF8A8F96);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setAudio(float[] samples, int channels, int startFrame, int endFrame) {
        this.samples = samples;
        this.channels = Math.max(1, channels);
        this.startFrame = startFrame;
        this.endFrame = endFrame;
        invalidate();
    }

    public void setSelection(int startFrame, int endFrame) {
        this.startFrame = startFrame;
        this.endFrame = endFrame;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float mid = height / 2f;
        canvas.drawLine(0, mid, width, mid, centrePaint);

        int frames = samples.length / channels;
        if (frames <= 0) {
            textPaint.setTextSize(13 * getResources().getDisplayMetrics().density);
            canvas.drawText(emptyText, width / 2f, mid, textPaint);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float columnWidth = Math.max(1f, density);
        int columns = Math.max(1, (int) (width / columnWidth));
        int framesPerColumn = Math.max(1, frames / columns);

        for (int column = 0; column < columns; column++) {
            int from = column * framesPerColumn;
            int to = Math.min(frames, from + framesPerColumn);
            if (from >= to) break;
            float max = -1f;
            float min = 1f;
            for (int frame = from; frame < to; frame++) {
                for (int channel = 0; channel < channels; channel++) {
                    float value = samples[frame * channels + channel];
                    if (value > max) max = value;
                    if (value < min) min = value;
                }
            }
            boolean inside = to > startFrame && from < endFrame;
            Paint paint = inside ? keptPaint : droppedPaint;
            float x = column * columnWidth;
            float top = mid - max * mid * 0.92f;
            float bottom = mid - min * mid * 0.92f;
            canvas.drawRect(x, top, x + columnWidth, Math.max(bottom, top + 1f), paint);
        }
    }
}
