package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/** One buffer per save shard. Only page references move as the buffer grows. */
public final class SaveBuffer399s24 extends OutputStream {
    private final byte[] first = new byte[256];
    private byte[] page = first;
    private ArrayList<byte[]> full;
    private int used;
    private int size;

    private SaveBuffer399s24() {}

    public static byte[] serialize(Object value) throws IOException {
        SaveBuffer399s24 buffer = new SaveBuffer399s24();
        try (ObjectOutputStream out = new UTF8ObjectOutputStream(buffer)) {
            out.writeObject(value);
        }
        return buffer.toByteArray();
    }

    private void ensureSpace() {
        if (used == page.length) {
            // Keep the first KiB free of list allocations, even when split across two pages.
            if (page == first) {
                page = new byte[768];
            } else {
                if (full == null) full = new ArrayList<byte[]>();
                full.add(page);
                page = new byte[size == 1024 ? 2048 : Math.min(page.length * 2, 32 * 1024)];
            }
            used = 0;
        }
    }

    @Override
    public void write(int value) {
        if (size == Integer.MAX_VALUE) throw new OutOfMemoryError();
        ensureSpace();
        page[used++] = (byte) value;
        size++;
    }

    @Override
    public void write(byte[] bytes, int offset, int length) {
        int available = bytes.length;
        if (offset < 0 || length < 0 || offset > available - length) {
            throw new IndexOutOfBoundsException();
        }
        if (length > Integer.MAX_VALUE - size) throw new OutOfMemoryError();
        while (length > 0) {
            ensureSpace();
            int count = Math.min(length, page.length - used);
            System.arraycopy(bytes, offset, page, used, count);
            used += count;
            size += count;
            offset += count;
            length -= count;
        }
    }

    private byte[] toByteArray() {
        byte[] result = new byte[size];
        int offset = 0;
        if (page != first) {
            System.arraycopy(first, 0, result, 0, first.length);
            offset = first.length;
        }
        for (int i = 0; full != null && i < full.size(); i++) {
            byte[] block = full.get(i);
            System.arraycopy(block, 0, result, offset, block.length);
            offset += block.length;
        }
        System.arraycopy(page, 0, result, offset, used);
        return result;
    }
}
