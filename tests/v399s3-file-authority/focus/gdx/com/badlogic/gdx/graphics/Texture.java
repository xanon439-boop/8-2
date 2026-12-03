package com.badlogic.gdx.graphics;

import com.badlogic.gdx.files.FileHandle;

public class Texture {
    public enum TextureFilter { Linear }

    public final FileHandle source;
    public boolean disposed;
    public TextureFilter filter;

    public Texture(FileHandle source) {
        this.source = source;
    }

    public int getWidth() { return 512; }
    public int getHeight() { return 512; }
    public void setFilter(TextureFilter min, TextureFilter mag) { filter = min; }
    public void dispose() { disposed = true; }
}
