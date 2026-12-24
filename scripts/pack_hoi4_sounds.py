"""Convert a JSON map of output filenames and source PCM WAV paths."""

import argparse
import json
from pathlib import Path
import struct
import wave

RATE = 22050
MAX_FRAMES = RATE * 16 // 10
FADE_FRAMES = round(RATE * 0.030)


def convert(source, destination):
    with wave.open(source, "rb") as wav:
        channels, width, rate = wav.getparams()[:3]
        if channels not in (1, 2) or width not in (1, 2, 3):
            raise ValueError("expected mono or stereo 8/16/24-bit PCM")
        raw = wav.readframes((rate * 16 + 9) // 10 + 1)

    # Decode signed little-endian PCM except for unsigned 8-bit samples.
    def sample(offset):
        if width == 1:
            return (raw[offset] - 128) * 256
        if width == 2:
            return struct.unpack_from("<h", raw, offset)[0]
        return int.from_bytes(raw[offset:offset + 3], "little", signed=True) / 256

    stride = width * channels
    mono = []
    for offset in range(0, len(raw), stride):
        value = sample(offset)
        if channels == 2:
            value = (value + sample(offset + width)) / 2
        mono.append(value)

    count = min(MAX_FRAMES, (len(mono) * RATE + rate - 1) // rate)
    fade = min(count, FADE_FRAMES)
    pcm = bytearray(count * 2)
    for i in range(count):
        index, remainder = divmod(i * rate, RATE)
        left = mono[index]
        right = mono[min(index + 1, len(mono) - 1)]
        value = left + (right - left) * remainder / RATE
        if i >= count - fade:
            value *= (count - 1 - i) / max(1, fade - 1)
        struct.pack_into("<h", pcm, i * 2, max(-32768, min(32767, round(value))))

    with wave.open(destination, "wb") as wav:
        wav.setparams((1, 2, RATE, count, "NONE", "not compressed"))
        wav.writeframes(pcm)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--map", required=True, type=Path)
    parser.add_argument("--out-dir", required=True, type=Path)
    args = parser.parse_args()
    mapping = json.loads(args.map.read_text(encoding="utf-8-sig"))
    if not isinstance(mapping, dict):
        parser.error("expected a JSON object")
    args.out_dir.mkdir(parents=True, exist_ok=True)
    for name, source in mapping.items():
        if Path(name).name != name or Path(name).suffix.lower() != ".wav":
            parser.error(f"expected a WAV filename: {name!r}")
        output = args.out_dir / name
        convert(source, str(output))
        print(f"{name}: {output.stat().st_size} bytes")


if __name__ == "__main__":
    main()
