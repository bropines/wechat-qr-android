package io.github.bropines.wechatqr;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;

/** A QR code read from a picture. */
public final class QrCode {
    private final byte[] bytes;
    private final float[] corners;

    QrCode(byte[] bytes, float[] corners) {
        this.bytes = bytes;
        this.corners = corners;
    }

    /**
     * The contents as the decoder gives them. Text in a legacy encoding (a Kanji or Hanzi segment,
     * or an ECI one) comes in that encoding, not converted to UTF-8.
     */
    public byte[] getBytes() {
        return bytes.clone();
    }

    /**
     * The contents as text: as UTF-8 when they are valid UTF-8, else as ISO-8859-1, so every byte
     * still becomes a character. Text in another encoding needs {@link #getBytes()}.
     */
    public String getText() {
        try {
            return Charset.forName("UTF-8").newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("ISO-8859-1"));
        }
    }

    /**
     * The code's corners in bitmap pixels, as x and y of its own top-left, top-right, bottom-right
     * and bottom-left (eight numbers): a code turned a quarter clockwise has its top-left at the
     * top right of the picture. Approximate, to about a module. Null when the decoder gave none.
     */
    public float[] getCorners() {
        return corners == null ? null : corners.clone();
    }
}
