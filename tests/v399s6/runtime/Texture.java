package com.badlogic.gdx.graphics;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.DataInputStream;
import java.io.IOException;

public class Texture extends GLTexture {
    private final int width;
    private final int height;

    public Texture(FileHandle file) {
        super(GL20.GL_TEXTURE_2D, 0);
        try (DataInputStream source = new DataInputStream(file.read())) {
            if (source.readLong() != 0x89504e470d0a1a0aL) throw new IOException("PNG header");
            source.readInt();
            source.readInt();
            width = source.readInt();
            height = source.readInt();
        } catch (IOException error) {
            throw new GdxRuntimeException("Invalid PNG " + file, error);
        }
    }

    public Texture(FileHandle file, Pixmap.Format format, boolean mipmaps) { this(file); }
    public Texture(FileHandle file, boolean mipmaps) { this(file); }
    public Texture(String path) { this(com.badlogic.gdx.Gdx.files.internal(path)); }

    @Override public int getWidth() { return width; }
    @Override public int getHeight() { return height; }
    @Override public int getDepth() { return 0; }
    @Override public boolean isManaged() { return false; }
    @Override protected void reload() {}
}
