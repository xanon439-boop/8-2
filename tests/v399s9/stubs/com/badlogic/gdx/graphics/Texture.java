package com.badlogic.gdx.graphics;
import com.badlogic.gdx.files.FileHandle;
public final class Texture {
    public final String path;
    public int disposals;
    public Texture(FileHandle file) { path = file.path; }
    public int getWidth() { return 16; }
    public int getHeight() { return 16; }
    public void dispose() { disposals++; }
}
