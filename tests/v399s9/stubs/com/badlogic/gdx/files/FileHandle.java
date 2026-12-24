package com.badlogic.gdx.files;
public final class FileHandle {
    public final String path;
    private final boolean present;
    public FileHandle(String path, boolean present) {
        this.path = path;
        this.present = present;
    }
    public boolean exists() { return present; }
}
