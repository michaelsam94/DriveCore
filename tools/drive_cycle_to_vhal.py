#!/usr/bin/env python3
"""Replay a DriveCore scenario CSV into the AAOS emulator VHAL at 10 Hz.

Speed is injected as PERF_VEHICLE_SPEED (0x11600207) in m/s.
Gear is injected as GEAR_SELECTION (0x11400400) using VehicleGear bitmasks
(P=4, R=2, N=1, D=8).

Confirm the command syntax on the image:
    adb shell cmd car_service -h
"""

import argparse
import csv
import subprocess
import time

SPEED_PROP = "0x11600207"
GEAR_PROP = "0x11400400"
GEAR = {"P": 4, "R": 2, "N": 1, "D": 8}


def inject(prop: str, value: str) -> None:
    subprocess.run(
        ["adb", "shell", "cmd", "car_service", "inject-vhal-event", prop, "0", value],
        check=False,
    )


def rows(path: str):
    with open(path, newline="") as handle:
        for row in csv.DictReader(handle):
            yield (
                float(row["t_s"]),
                float(row["speed_kmh"]) / 3.6,
                GEAR[row["gear"].strip()],
            )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("csv")
    parser.add_argument("--rate", type=float, default=10.0)
    args = parser.parse_args()
    samples = list(rows(args.csv))
    if not samples:
        raise SystemExit("scenario is empty")
    period = 1.0 / args.rate
    start = time.monotonic()
    index = 0
    while index < len(samples) - 1:
        elapsed = time.monotonic() - start
        while index + 1 < len(samples) and samples[index + 1][0] <= elapsed:
            index += 1
        _, speed, gear = samples[index]
        inject(SPEED_PROP, f"{speed:.3f}")
        inject(GEAR_PROP, str(gear))
        time.sleep(period)


if __name__ == "__main__":
    main()
