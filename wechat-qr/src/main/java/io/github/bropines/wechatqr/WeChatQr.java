package io.github.bropines.wechatqr;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * WeChat's QR code decoder (Tencent's, from opencv_contrib) without its neural networks, linked
 * with only the parts of OpenCV it needs.
 *
 * <p>Nothing is kept between calls. Decoding a large picture takes a while: call it off the main
 * thread.
 */
public final class WeChatQr {
    static {
        System.loadLibrary("wechatqr");
    }

    private WeChatQr() {}

    /**
     * Reads the QR code in {@code bitmap}, which may be of any config and is left as it was.
     * Transparent pixels count as white.
     *
     * <p>Meant for a picture with one code: without its networks the decoder looks at the picture
     * as a whole, and several codes in it are often read as none. Crop to a code to read each.
     *
     * @return what was read, usually one code; empty when none was.
     * @throws IllegalArgumentException if the bitmap is recycled.
     * @throws IllegalStateException if the bitmap could not be read or the decoder failed.
     */
    public static List<QrCode> decode(Bitmap bitmap) {
        if (bitmap.isRecycled()) throw new IllegalArgumentException("The bitmap is recycled");
        Bitmap argb = bitmap;
        if (bitmap.getConfig() != Bitmap.Config.ARGB_8888) {
            argb = bitmap.copy(Bitmap.Config.ARGB_8888, false);
            if (argb == null) throw new IllegalStateException("Could not convert the bitmap to ARGB_8888");
        }
        Object[] found;
        try {
            found = nativeDecode(argb, argb.hasAlpha());
        } finally {
            if (argb != bitmap) argb.recycle();
        }
        if (found == null) throw new IllegalStateException("The decoder failed; see the log (tag WeChatQr)");
        if (found.length == 0) return Collections.emptyList();
        List<QrCode> codes = new ArrayList<>(found.length / 2);
        for (int i = 0; i < found.length; i += 2) {
            codes.add(new QrCode((byte[]) found[i], (float[]) found[i + 1]));
        }
        return Collections.unmodifiableList(codes);
    }

    /** Pairs of contents (byte[]) and corners (float[8] or null); null on failure. */
    private static native Object[] nativeDecode(Bitmap bitmap, boolean hasAlpha);
}
