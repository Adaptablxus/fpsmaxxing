import glob
import os
import re
import statistics
import sys


def parse_report(path):
    text = open(path, encoding="utf-8").read()
    def number(pattern, default=None):
        match = re.search(pattern, text)
        return float(match.group(1)) if match else default
    return {
        "avg": number(r"Average FPS: ([\d.]+)"),
        "low": number(r"1% low FPS: ([\d.]+)"),
        "p99": number(r"p99 frame ([\d.]+) ms"),
        "visible_min": number(r"Visible radius: (\d+)-"),
        "visible_max": number(r"Visible radius: \d+-(\d+)"),
        "res_min": number(r"Dynamic resolution: ([\d.]+)-"),
        "res_max": number(r"Dynamic resolution: [\d.]+-([\d.]+)"),
        "cull_min": number(r"Effective entity cull: ([\d.]+)-"),
        "cull_max": number(r"Effective entity cull: [\d.]+-([\d.]+)"),
    }


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "bench-results"
    groups = {}
    for path in glob.glob(os.path.join(root, "*.txt")):
        name = os.path.basename(path)
        match = re.match(r"(.+?)-run\d+-", name)
        if not match:
            continue
        label = match.group(1)
        if label.endswith("-test") or label in {"smoke", "tune", "tune2", "target90-check"}:
            continue
        groups.setdefault(label, []).append(parse_report(path))

    print(f"{'state':<20} {'runs':>4} {'avg FPS':>8} {'1% low':>8} {'p99 ms':>7} {'visible':>10} {'resolution':>12} {'cull px':>9}")
    for label in sorted(groups):
        rows = groups[label]
        def avg(key):
            values = [r[key] for r in rows if r[key] is not None]
            return statistics.mean(values) if values else 0.0
        print(
            f"{label:<20} {len(rows):>4} {avg('avg'):>8.1f} {avg('low'):>8.1f} "
            f"{avg('p99'):>7.1f} {avg('visible_min'):>4.0f}-{avg('visible_max'):<4.0f} "
            f"{avg('res_min'):>5.0f}-{avg('res_max'):<5.0f}% "
            f"{avg('cull_min'):>4.1f}-{avg('cull_max'):<4.1f}"
        )


if __name__ == "__main__":
    main()
