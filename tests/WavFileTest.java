import app.murmur.WavFile;

/** Plain-JVM checks for WAV reading, slicing and writing. Run: java -cp out WavFileTest */
public class WavFileTest {
    private static int passed = 0, failed = 0;

    private static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("ok   " + name); }
        else { failed++; System.out.println("FAIL " + name); }
    }

    private static byte[] header(int format, int channels, int rate, int bits, int dataSize, byte[] extraChunk) {
        byte[] extra = extraChunk == null ? new byte[0] : extraChunk;
        byte[] out = new byte[44 + extra.length + dataSize];
        put(out, 0, "RIFF");
        putInt(out, 4, 36 + extra.length + dataSize);
        put(out, 8, "WAVE");
        put(out, 12, "fmt ");
        putInt(out, 16, 16);
        out[20] = (byte) format; out[21] = 0;
        out[22] = (byte) channels; out[23] = 0;
        putInt(out, 24, rate);
        putInt(out, 28, rate * channels * bits / 8);
        out[32] = (byte) (channels * bits / 8); out[33] = 0;
        out[34] = (byte) bits; out[35] = 0;
        int cursor = 36;
        if (extra.length > 0) {
            System.arraycopy(extra, 0, out, cursor, extra.length);
            cursor += extra.length;
        }
        put(out, cursor, "data");
        putInt(out, cursor + 4, dataSize);
        return out;
    }

    private static void put(byte[] out, int offset, String tag) {
        for (int i = 0; i < 4; i++) out[offset + i] = (byte) tag.charAt(i);
    }

    private static void putInt(byte[] out, int offset, int value) {
        out[offset] = (byte) (value & 0xFF);
        out[offset + 1] = (byte) ((value >> 8) & 0xFF);
        out[offset + 2] = (byte) ((value >> 16) & 0xFF);
        out[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }

    private static byte[] wav16(int channels, int rate, int... pcm) {
        byte[] out = header(1, channels, rate, 16, pcm.length * 2, null);
        int offset = 44;
        for (int value : pcm) {
            out[offset++] = (byte) (value & 0xFF);
            out[offset++] = (byte) ((value >> 8) & 0xFF);
        }
        return out;
    }

    public static void main(String[] args) {
        byte[] mono = wav16(1, 8000, 0, 16384, -16384, 32767, -32768);
        WavFile parsed = WavFile.parse(mono);
        check("sample rate", parsed.sampleRate == 8000);
        check("channels", parsed.channels == 1);
        check("bits", parsed.bitsPerSample == 16);
        check("frames", parsed.frames() == 5);
        check("duration", Math.abs(parsed.durationSeconds() - 5.0 / 8000) < 1e-9);
        check("silence is zero", Math.abs(parsed.samples[0]) < 1e-6);
        check("half amplitude", Math.abs(parsed.samples[1] - 0.5f) < 0.001f);
        check("negative half", Math.abs(parsed.samples[2] + 0.5f) < 0.001f);
        check("clipping high", parsed.samples[3] > 0.999f);
        check("clipping low", parsed.samples[4] <= -0.999f);

        byte[] stereo = wav16(2, 44100, 100, -100, 200, -200);
        WavFile st = WavFile.parse(stereo);
        check("stereo frames", st.frames() == 2);
        check("stereo interleaved", st.samples.length == 4);

        float[] cut = WavFile.slice(st.samples, 2, 1, 2);
        check("slice length", cut.length == 2);
        check("slice picks the right frame", Math.abs(cut[0] - 200 / 32768f) < 0.001f);
        float[] clamped = WavFile.slice(st.samples, 2, -5, 99);
        check("slice clamps", clamped.length == 4);
        float[] empty = WavFile.slice(st.samples, 2, 2, 1);
        check("empty slice", empty.length == 0);

        byte[] written = WavFile.toWav16(new float[]{0f, 0.5f, -0.5f, 1f}, 16000, 1);
        WavFile again = WavFile.parse(written);
        check("round trip header", again.sampleRate == 16000 && again.channels == 1 && again.bitsPerSample == 16);
        check("round trip frames", again.frames() == 4);
        check("round trip values", Math.abs(again.samples[1] - 0.5f) < 0.001f && Math.abs(again.samples[2] + 0.5f) < 0.001f);
        check("round trip clamps above 1", again.samples[3] > 0.999f);

        byte[] eightBit = header(1, 1, 8000, 8, 3, null);
        eightBit[44] = (byte) 128; eightBit[45] = (byte) 255; eightBit[46] = 0;
        WavFile eight = WavFile.parse(eightBit);
        check("8-bit silence at 128", Math.abs(eight.samples[0]) < 1e-6);
        check("8-bit max", eight.samples[1] > 0.99f);
        check("8-bit min", eight.samples[2] <= -0.99f);

        byte[] twentyFour = header(1, 1, 8000, 24, 6, null);
        twentyFour[44] = 0; twentyFour[45] = 0; twentyFour[46] = (byte) 0x80;   // -1.0
        twentyFour[47] = (byte) 0xFF; twentyFour[48] = (byte) 0xFF; twentyFour[49] = 0x7F; // ~1.0
        WavFile tf = WavFile.parse(twentyFour);
        check("24-bit min", tf.samples[0] <= -0.999f);
        check("24-bit max", tf.samples[1] > 0.999f);

        byte[] listChunk = new byte[]{'L', 'I', 'S', 'T', 4, 0, 0, 0, 'a', 'b', 'c', 'd'};
        byte[] withExtra = header(1, 1, 8000, 16, 2, listChunk);
        withExtra[withExtra.length - 2] = 0;
        withExtra[withExtra.length - 1] = (byte) 0x40; // 16384, little endian
        WavFile extra = WavFile.parse(withExtra);
        check("skips unknown chunks", Math.abs(extra.samples[0] - 0.5f) < 0.01f);

        boolean threw = false;
        try { WavFile.parse(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45}); } catch (IllegalArgumentException e) { threw = true; }
        check("rejects non-WAV", threw);

        byte[] badEncoding = header(6, 1, 8000, 8, 1, null);
        boolean threwEncoding = false;
        try { WavFile.parse(badEncoding); } catch (IllegalArgumentException e) { threwEncoding = true; }
        check("rejects non-PCM encodings", threwEncoding);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
