# Campaign AI settings regression

Run against the baksmali output and translated JAR of the same release DEX. The harness takes the existing `_2` reader from each saved-game loader and executes it with the shipped `SaveSafe` and save data class. It supplies an isolated file host and records the selected path and load outcome. It leaves the supplied files untouched and removes the temporary fixture on exit.

```sh
export AOC2_TOOLCHAIN=/path/to/aoc2-toolchain
export JAVA_HOME=/path/to/jdk
bash run.sh /path/to/baksmali-output /path/to/dex2jar/lib /path/to/release.jar
```

`AOC2_TOOLCHAIN` defaults to `/workspace/aoc2-toolchain` and contains the smali JARs under `jars/`. Omit `JAVA_HOME` to use `java` and `javac` from `PATH`.

The release mode checks legacy and modern loaders through both local and internal file handles. It covers absence after two different prior settings, valid zero and positive values, corrupt streams, unexpected or null objects, a nonfinite value and a directory in place of the settings file. The host test exercises the actual settings block without running full campaign initialization or Android UI.

When using the unmodified baseline from before this fix, pass `baseline` as the optional fourth argument. It verifies that both loaders preserve the previous aggression value on an absent file, and that present values still restore correctly.
