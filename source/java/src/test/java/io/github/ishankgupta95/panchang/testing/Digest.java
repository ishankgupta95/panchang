package io.github.ishankgupta95.panchang.testing;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 over doubles, little-endian, or over lines, as the goldens take it. */
public final class Digest {
    private final MessageDigest sha;
    private final ByteBuffer block = ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN);

    public Digest() {
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A line of text instead of a double. */
    public void push(String line) {
        pushText(line + "\n");
    }

    /** Text as it is, with no end of line. */
    public void pushText(String text) {
        sha.update(text.getBytes(StandardCharsets.UTF_8));
    }

    public void push(double value) {
        block.putLong(Double.doubleToRawLongBits(value));
        if (!block.hasRemaining()) {
            flush();
        }
    }

    public String hex() {
        flush();
        return HexFormat.of().formatHex(sha.digest());
    }

    private void flush() {
        sha.update(block.array(), 0, block.position());
        block.clear();
    }
}
