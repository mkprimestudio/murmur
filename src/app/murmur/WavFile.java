package app.murmur;

/**
 * WAV reading, slicing and writing, as plain Java over byte arrays.
 *
 * Kept free of android.* so the part that decides whether your audio comes out
 * right can be tested on a desktop JVM. Supports PCM 8/16/24/32-bit, 32-bit
 * float, and WAVE_FORMAT_EXTENSIBLE wrappers around those.
 */
public final class WavFile {

    public final int sampleRate;
    public final int channels;
    public final int bitsPerSample;
    public final int formatCode; // 1 = PCM, 3 = IEEE float
    public final float[] samples; // interleaved, -1..1

    public WavFile(int sampleRate, int channels, int bitsPerSample, int formatCode, float[] samples) {
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.bitsPerSample = bitsPerSample;
        this.formatCode = formatCode;
        this.samples = samples;
    }

    public int frames() {
        return channels > 0 ? samples.length / channels : 0;
    }

    public double durationSeconds() {
        return sampleRate > 0 ? (double) frames() / sampleRate : 0;
    }

    private static int u16(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static long u32(byte[] data, int offset) {
        return (data[offset] & 0xFFL) | ((data[offset + 1] & 0xFFL) << 8)
                | ((data[offset + 2] & 0xFFL) << 16) | ((data[offset + 3] & 0xFFL) << 24);
    }

    private static String tag(byte[] data, int offset) {
        return new String(new byte[]{data[offset], data[offset + 1], data[offset + 2], data[offset + 3]},
                java.nio.charset.StandardCharsets.US_ASCII);
    }

    public static WavFile parse(byte[] data) {
        if (data == null || data.length < 44) throw new IllegalArgumentException("file too short");
        if (!"RIFF".equals(tag(data, 0)) || !"WAVE".equals(tag(data, 8))) {
            throw new IllegalArgumentException("not a WAV file");
        }

        int audioFormat = 0;
        int channelCount = 0;
        int rate = 0;
        int bits = 0;
        int dataOffset = -1;
        int dataLength = 0;

        int cursor = 12;
        while (cursor + 8 <= data.length) {
            String id = tag(data, cursor);
            long size = u32(data, cursor + 4);
            int body = cursor + 8;
            if (size < 0 || body + size > data.length) {
                // Some writers put a bogus size on the last chunk; clamp instead of failing.
                size = data.length - body;
            }
            if ("fmt ".equals(id) && size >= 16) {
                audioFormat = u16(data, body);
                channelCount = u16(data, body + 2);
                rate = (int) u32(data, body + 4);
                bits = u16(data, body + 14);
                if (audioFormat == 0xFFFE && size >= 40) {
                    audioFormat = u16(data, body + 24); // first two bytes of the subformat GUID
                }
            } else if ("data".equals(id)) {
                dataOffset = body;
                dataLength = (int) size;
                break;
            }
            cursor = body + (int) size + (int) (size % 2); // chunks are word aligned
        }

        if (channelCount <= 0 || rate <= 0 || dataOffset < 0) {
            throw new IllegalArgumentException("missing fmt or data chunk");
        }
        if (audioFormat != 1 && audioFormat != 3) {
            throw new IllegalArgumentException("unsupported encoding " + audioFormat);
        }
        if (bits % 8 != 0 || bits < 8 || bits > 32) {
            throw new IllegalArgumentException("unsupported bit depth " + bits);
        }

        int bytesPerSample = bits / 8;
        int total = dataLength / bytesPerSample;
        float[] samples = new float[total];
        for (int i = 0; i < total; i++) {
            int offset = dataOffset + i * bytesPerSample;
            samples[i] = readSample(data, offset, bytesPerSample, audioFormat);
        }
        return new WavFile(rate, channelCount, bits, audioFormat, samples);
    }

    private static float readSample(byte[] data, int offset, int bytes, int formatCode) {
        if (formatCode == 3) {
            int raw = (int) u32(data, offset);
            return Float.intBitsToFloat(raw);
        }
        switch (bytes) {
            case 1:
                return ((data[offset] & 0xFF) - 128) / 128f;
            case 2: {
                short value = (short) ((data[offset] & 0xFF) | (data[offset + 1] << 8));
                return value / 32768f;
            }
            case 3: {
                int value = (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8) | (data[offset + 2] << 16);
                return value / 8388608f;
            }
            default: {
                long raw = (data[offset] & 0xFFL) | ((data[offset + 1] & 0xFFL) << 8)
                        | ((data[offset + 2] & 0xFFL) << 16) | ((data[offset + 3] & 0xFFL) << 24);
                return (float) (raw / 2147483648.0);
            }
        }
    }

    /** Copies frames [startFrame, endFrame) into a new interleaved array. */
    public static float[] slice(float[] samples, int channels, int startFrame, int endFrame) {
        int totalFrames = samples.length / channels;
        int start = Math.max(0, Math.min(startFrame, totalFrames));
        int end = Math.max(start, Math.min(endFrame, totalFrames));
        float[] out = new float[(end - start) * channels];
        System.arraycopy(samples, start * channels, out, 0, out.length);
        return out;
    }

    /** Writes 16-bit PCM, the format every player understands. */
    public static byte[] toWav16(float[] samples, int sampleRate, int channels) {
        int bytesPerSample = 2;
        int dataSize = samples.length * bytesPerSample;
        byte[] out = new byte[44 + dataSize];
        writeTag(out, 0, "RIFF");
        writeInt(out, 4, 36 + dataSize);
        writeTag(out, 8, "WAVE");
        writeTag(out, 12, "fmt ");
        writeInt(out, 16, 16);
        writeShort(out, 20, 1);
        writeShort(out, 22, channels);
        writeInt(out, 24, sampleRate);
        writeInt(out, 28, sampleRate * channels * bytesPerSample);
        writeShort(out, 32, channels * bytesPerSample);
        writeShort(out, 34, 16);
        writeTag(out, 36, "data");
        writeInt(out, 40, dataSize);
        int offset = 44;
        for (float sample : samples) {
            int value = Math.round(Math.max(-1f, Math.min(1f, sample)) * 32767f);
            out[offset++] = (byte) (value & 0xFF);
            out[offset++] = (byte) ((value >> 8) & 0xFF);
        }
        return out;
    }

    private static void writeTag(byte[] out, int offset, String value) {
        for (int i = 0; i < 4; i++) out[offset + i] = (byte) value.charAt(i);
    }

    private static void writeInt(byte[] out, int offset, int value) {
        out[offset] = (byte) (value & 0xFF);
        out[offset + 1] = (byte) ((value >> 8) & 0xFF);
        out[offset + 2] = (byte) ((value >> 16) & 0xFF);
        out[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }

    private static void writeShort(byte[] out, int offset, int value) {
        out[offset] = (byte) (value & 0xFF);
        out[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }
}
