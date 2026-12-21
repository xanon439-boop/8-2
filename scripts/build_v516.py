#!/usr/bin/env python3
"""v516: province buildings on the terrain map."""
import build_v515

version = "v516"
base = build_v515.base
sources = build_v515.sources
overlay = build_v515.overlay


def main():
    previous = build_v515.version
    try:
        build_v515.version = version
        build_v515.main()
    finally:
        build_v515.version = previous


if __name__ == "__main__":
    main()
