#!/usr/bin/env python3
"""Build v399s30 with wartime resistance costs independent of territorial control."""
import build_v399s29 as s29
import v399s30_occupation as occupation


def post_overlay(smali):
    s29.post_overlay(smali)
    occupation.patch_all(smali)


def main():
    s29.base.main(version="v399s30", extra_sources=s29.gameplay_sources(),
                  source_overrides=s29.source_overrides(), post_overlay=post_overlay,
                  description=__doc__)


if __name__ == "__main__":
    main()
