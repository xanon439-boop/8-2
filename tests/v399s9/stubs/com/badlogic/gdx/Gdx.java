package com.badlogic.gdx;
import com.badlogic.gdx.files.FileHandle;
public final class Gdx {
    public interface Files { FileHandle internal(String path); }
    public static Files files;
}
