package io.github.bropines.wechatqr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(AndroidJUnit4.class)
public class WeChatQrTest {
    private static final int MODULE = 10;
    private static final int LEFT = 200;
    private static final int TOP = 150;

    @Test
    public void readsTheTextAndTheCorners() throws Exception {
        Bitmap code = code("https://example.com/hello", Color.BLACK);
        QrCode found = one(WeChatQr.decode(onto(code, Color.WHITE)));
        assertEquals("https://example.com/hello", found.getText());
        float right = LEFT + code.getWidth();
        float bottom = TOP + code.getHeight();
        assertCorners(found, LEFT, TOP, right, TOP, right, bottom, LEFT, bottom);
    }

    @Test
    public void cornersFollowTheCodeWhenItIsTurned() throws Exception {
        Bitmap code = code("turned", Color.BLACK);
        Matrix quarter = new Matrix();
        quarter.postRotate(90);
        Bitmap turned = Bitmap.createBitmap(code, 0, 0, code.getWidth(), code.getHeight(), quarter, false);
        QrCode found = one(WeChatQr.decode(onto(turned, Color.WHITE)));
        assertEquals("turned", found.getText());
        float right = LEFT + turned.getWidth();
        float bottom = TOP + turned.getHeight();
        // The code's own top-left is now at the picture's top right, and so on clockwise.
        assertCorners(found, right, TOP, right, bottom, LEFT, bottom, LEFT, TOP);
    }

    @Test
    public void readsUtf8() throws Exception {
        assertEquals("Привет, 世界", one(WeChatQr.decode(onto(code("Привет, 世界", Color.BLACK), Color.WHITE))).getText());
    }

    @Test
    public void readsLightOnDark() throws Exception {
        assertEquals("inverted", one(WeChatQr.decode(onto(code("inverted", Color.WHITE), Color.BLACK))).getText());
    }

    @Test
    public void transparentCountsAsWhite() throws Exception {
        Bitmap picture = onto(code("transparent", Color.BLACK), Color.TRANSPARENT);
        assertTrue(picture.hasAlpha());
        assertEquals("transparent", one(WeChatQr.decode(picture)).getText());
    }

    @Test
    public void readsOtherConfigsAndLeavesTheBitmapAlone() throws Exception {
        Bitmap rgb565 = onto(code("565", Color.BLACK), Color.WHITE).copy(Bitmap.Config.RGB_565, false);
        assertEquals("565", one(WeChatQr.decode(rgb565)).getText());
        assertFalse(rgb565.isRecycled());
        assertEquals(Bitmap.Config.RGB_565, rgb565.getConfig());
    }

    @Test
    public void findsNothingWhereThereIsNothing() {
        Bitmap blank = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888);
        blank.eraseColor(Color.LTGRAY);
        assertTrue(WeChatQr.decode(blank).isEmpty());
        assertTrue(WeChatQr.decode(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)).isEmpty());
    }

    @Test
    public void refusesARecycledBitmap() {
        Bitmap gone = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        gone.recycle();
        assertThrows(IllegalArgumentException.class, () -> WeChatQr.decode(gone));
    }

    @Test
    public void bytesThatAreNotUtf8BecomeLatin1() {
        assertEquals("café", new QrCode(new byte[] {'c', 'a', 'f', (byte) 0xe9}, null).getText());
    }

    private static QrCode one(List<QrCode> codes) {
        assertEquals(1, codes.size());
        return codes.get(0);
    }

    private static void assertCorners(QrCode code, float... expected) {
        float[] corners = code.getCorners();
        assertNotNull(corners);
        assertEquals(8, corners.length);
        for (int i = 0; i < 8; i++) assertEquals("corner number " + i, expected[i], corners[i], 1.5f * MODULE);
    }

    /** A code of 10 px modules drawn in {@code dark}, with no quiet zone, on a transparent bitmap. */
    private static Bitmap code(String text, int dark) throws Exception {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.MARGIN, 0);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        BitMatrix modules = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1, 1, hints);
        int size = modules.getWidth();
        Bitmap small = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) small.setPixel(x, y, modules.get(x, y) ? dark : Color.TRANSPARENT);
        }
        return Bitmap.createScaledBitmap(small, size * MODULE, size * MODULE, false);
    }

    private static Bitmap onto(Bitmap code, int background) {
        Bitmap picture = Bitmap.createBitmap(900, 700, Bitmap.Config.ARGB_8888);
        picture.eraseColor(background);
        new Canvas(picture).drawBitmap(code, LEFT, TOP, null);
        return picture;
    }
}
