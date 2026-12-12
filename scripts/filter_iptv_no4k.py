#!/usr/bin/env python3
"""
Filter out 4K/UHD/2160/8K channels from an IPTV M3U playlist to prevent OOM/VDEC
freezes on 1GB RAM low-end projectors (e.g., Xming Q3 / Formovie MT5862).

Usage:
    python filter_iptv_no4k.py input_iptv.m3u output_iptv_no4k.m3u
"""
import re
import sys


def filter_m3u(src_path: str, dst_path: str) -> None:
    with open(src_path, "r", encoding="utf-8", errors="ignore") as f:
        lines = f.read().splitlines()

    out_lines = []
    removed = []
    i = 0
    while i < len(lines):
        line = lines[i]
        if line.startswith("#EXTM3U"):
            out_lines.append(line)
            i += 1
            continue
        if line.startswith("#EXTINF"):
            url_line = lines[i + 1] if i + 1 < len(lines) else ""
            if re.search(r"(4k|uhd|2160|8k)", line, re.I) or re.search(r"(4k|uhd|2160|8k)", url_line, re.I):
                removed.append(line.split(",")[-1].strip())
            else:
                out_lines.append(line)
                if url_line:
                    out_lines.append(url_line)
            i += 2
            continue
        if line.strip():
            out_lines.append(line)
        i += 1

    with open(dst_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out_lines) + "\n")

    kept = sum(1 for l in out_lines if l.startswith("#EXTINF"))
    print(f"Done: kept {kept} HD channels, removed {len(removed)} 4K/UHD channels: {removed}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print("Usage: python filter_iptv_no4k.py <input.m3u> <output_no4k.m3u>")
        sys.exit(1)
    filter_m3u(sys.argv[1], sys.argv[2])
