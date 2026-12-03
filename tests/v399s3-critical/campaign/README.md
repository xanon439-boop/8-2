# Campaign save regression

Run from a JVM with JDK 21 and the unpacked dex2jar tools when testing a DEX directly.

```sh
DEX2JAR_CP='/path/to/dex2jar/lib/*' ./run.sh /path/to/classes.dex
```

The same command accepts a dex2jar-translated game JAR. Set `JAVA_HOME` if the JDK lives outside `AOC2_TOOLCHAIN`. Each run creates and removes an isolated filesystem tree. Run as a non-root user on a POSIX filesystem for the permissions case.

The fixture invokes the production SaveStore, save and delete disk journals, and timelapse counter. It moves real directories and files to simulate interrupted transactions. An offline game host provides deterministic payloads and observes the native load callback's raw row index. The fixture does not boot the game or exercise its full object serialization or Android filesystem.
