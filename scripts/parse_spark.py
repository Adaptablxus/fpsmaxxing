import gzip
import struct
import sys
from collections import defaultdict


def read_varint(data, pos):
    value = 0
    shift = 0
    while True:
        byte = data[pos]
        pos += 1
        value |= (byte & 0x7F) << shift
        if not (byte & 0x80):
            return value, pos
        shift += 7


def fields(data):
    pos = 0
    out = []
    while pos < len(data):
        key, pos = read_varint(data, pos)
        number = key >> 3
        wire = key & 7
        if wire == 0:
            value, pos = read_varint(data, pos)
        elif wire == 1:
            value = data[pos:pos + 8]
            pos += 8
        elif wire == 2:
            length, pos = read_varint(data, pos)
            value = data[pos:pos + length]
            pos += length
        elif wire == 5:
            value = data[pos:pos + 4]
            pos += 4
        else:
            raise ValueError(f"unsupported wire type {wire} at {pos}")
        out.append((number, wire, value))
    return out


def doubles(field_values):
    out = []
    for wire, value in field_values:
        if wire == 1:
            out.append(struct.unpack("<d", value)[0])
        elif wire == 2:
            for offset in range(0, len(value), 8):
                out.append(struct.unpack("<d", value[offset:offset + 8])[0])
    return out


def varints(field_values):
    out = []
    for wire, value in field_values:
        if wire == 0:
            out.append(value)
        elif wire == 2:
            pos = 0
            while pos < len(value):
                number, pos = read_varint(value, pos)
                out.append(number)
    return out


def text(field_values):
    for wire, value in field_values:
        if wire == 2:
            return value.decode("utf-8", "replace")
    return ""


def parse_stack_node(data):
    grouped = defaultdict(list)
    for number, wire, value in fields(data):
        grouped[number].append((wire, value))
    class_name = text(grouped[3])
    method_name = text(grouped[4])
    line = 0
    for wire, value in grouped[6]:
        if wire == 0:
            line = value
    times = doubles(grouped[8])
    children = varints(grouped[9])
    return {
        "class": class_name,
        "method": method_name,
        "line": line,
        "times": times,
        "children": children,
    }


def parse_thread(data):
    grouped = defaultdict(list)
    for number, wire, value in fields(data):
        grouped[number].append((wire, value))
    name = text(grouped[1])
    children = []
    for wire, value in grouped[3]:
        if wire == 2:
            children.append(parse_stack_node(value))
    times = doubles(grouped[4])
    roots = varints(grouped[5])
    return {"name": name, "children": children, "times": times, "roots": roots}


def parse_sampler(path):
    with open(path, "rb") as f:
        raw = f.read()
    if raw[:2] == b"\x1f\x8b":
        raw = gzip.decompress(raw)
    threads = []
    for number, wire, value in fields(raw):
        if number == 2 and wire == 2:
            threads.append(parse_thread(value))
    return threads


def summarize(threads, top_n=15, thread_filter=None):
    totals = defaultdict(float)
    lines = {}
    thread_totals = defaultdict(float)
    node_total = 0.0
    for thread in threads:
        name = thread["name"]
        if thread_filter and thread_filter.lower() not in name.lower():
            continue
        children = thread["children"]
        for index, node in enumerate(children):
            total = sum(node["times"])
            child_total = 0.0
            for child_index in node["children"]:
                if 0 <= child_index < len(children):
                    child_total += sum(children[child_index]["times"])
            self_time = max(0.0, total - child_total)
            key = (node["class"], node["method"])
            totals[key] += self_time
            thread_totals[(name, key)] += self_time
            node_total += self_time
            if node["line"] and key not in lines:
                lines[key] = node["line"]

    rows = sorted(totals.items(), key=lambda item: item[1], reverse=True)[:top_n]
    print(f"threads: {len(threads)}")
    print(f"filter: {thread_filter or 'all'}")
    # spark encodes execution samples in milliseconds (SamplerMode.EXECUTION
    # divides the microsecond sample duration by 1000).
    print(f"total self time: {node_total / 1000.0:.2f} s")
    print()
    print(f"{'#':>2}  {'self %':>7}  {'self ms':>8}  method")
    for index, ((class_name, method_name), value) in enumerate(rows, 1):
        percent = 100.0 * value / node_total if node_total else 0.0
        print(
            f"{index:>2}  {percent:7.2f}  {value:8.1f}  "
            f"{class_name}.{method_name}:{lines.get((class_name, method_name), 0)}"
        )
    return rows, node_total


def main():
    if len(sys.argv) < 2:
        print("usage: parse_spark.py <file.spark> [thread-filter]")
        raise SystemExit(2)
    path = sys.argv[1]
    thread_filter = sys.argv[2] if len(sys.argv) > 2 else None
    threads = parse_sampler(path)
    summarize(threads, 15, thread_filter)


if __name__ == "__main__":
    main()
