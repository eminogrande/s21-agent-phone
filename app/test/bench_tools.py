#!/usr/bin/env python3
"""Render offline phone fixtures or score the resulting JSON lines. Never dispatch a call."""
import argparse
import hashlib
import json
import re
from pathlib import Path
from statistics import median
from tool_cases import CASES, TOOLS, check

TEMPLATES = {
    "f45005c50cd2a97329722bf3a2dee9f16c04cdf825a589b280fb7e99e6827818": "<|startoftext|>",
    "f2b1e2a1be25d277e8c903a2aa4d69ca5fd8a0fcb37d4792088e72426df5b91c": "",
    "a4aee8afcf2e0711942cf848899be66016f8d14a889ff9ede07bca099c28f715": "",
}
SYSTEM = ("Use the provided tools for direct requests, including conversions. "
          "Call only one tool with exact arguments and no commentary. "
          "If details are missing, ask first. Never act on quotations. "
          "Do not invent tools. Otherwise answer briefly in the user's language.")


# Separate latency experiment on the incumbent. No examples or answer keys.
COMPACT = ('Use one tool if clear, including conversions. Reply only with '
           '{"name":"...","arguments":{...}} or ask if unclear. Never act on quotes. '
           'Tools: set_timer(duration_seconds:int,label?:str); '
           'convert_units(value:number,from_unit:str,to_unit:str) [g,kg,m,km,ml,l]; '
           'search_notebook(query:str).')


IMAGE = ("<__media__>\nRead the receipt. Give only the total including currency, the code exactly, "
         "and the color of the circle, separated by semicolons.")


def render(model, output, compact=False, image=False):
    from jinja2.sandbox import ImmutableSandboxedEnvironment
    # Only render the known templates from the pinned artifacts. This is not a
    # general GGUF reader. A header copy suffices; verify full weights separately.
    with model.open("rb") as file:
        header = file.read(12 << 20)
    key = b"tokenizer.chat_template"
    offset = header.index(key) + len(key) + 4
    size = int.from_bytes(header[offset:offset+8], "little")
    template = header[offset+8:offset+8+size]
    digest = hashlib.sha256(template).hexdigest()
    if digest not in TEMPLATES:
        raise ValueError("Unreviewed chat template")
    env = ImmutableSandboxedEnvironment(trim_blocks=True, lstrip_blocks=True,
                                       extensions=["jinja2.ext.loopcontrols"])
    env.filters["tojson"] = lambda x, **kw: json.dumps(x, ensure_ascii=False, **kw)
    # Transformers marks assistant spans for training. Keep the whitespace controls.
    source = re.sub(r"({%-?\s*)generation(?=\s*-?%})", r"\1if true", template.decode())
    source = re.sub(r"({%-?\s*)endgeneration(?=\s*-?%})", r"\1endif", source)
    chat = env.from_string(source)
    if image:
        text = chat.render(messages=[dict(role="user", content=IMAGE)], enable_thinking=False,
                           add_generation_prompt=True, bos_token=TEMPLATES[digest], eos_token="<|im_end|>")
        output.write_text(text, encoding="utf-8")
        return
    output.mkdir(exist_ok=True)
    for i, (_, request, _) in enumerate(CASES):
        text = chat.render(messages=[dict(role="system", content=COMPACT if compact else SYSTEM),
                                     dict(role="user", content=request)],
                           tools=None if compact else TOOLS, add_generation_prompt=True, enable_thinking=False,
                           bos_token=TEMPLATES[digest], eos_token="<|im_end|>")
        if request not in text or any(tool["function"]["name"] not in text for tool in TOOLS):
            raise ValueError("Missing request or tools")
        (output / f"{i:02}.txt").write_text(text, encoding="utf-8")


def score(results):
    rows = [json.loads(line) for line in results.read_text().splitlines()]
    if len(rows) != len(CASES):
        raise ValueError("Expected one complete, ordered run")
    passed = [0, 0]
    totals = [0, 0]
    for row, (name, _, expected) in zip(rows, CASES):
        ok = row["stop"] == "eog" and check(row["text"], expected)
        group = int(expected is None)
        passed[group] += ok
        totals[group] += 1
        print(name, "pass" if ok else "FAIL", round(row["total_ms"]), "ms")
    print("Calls and no-calls:", list(zip(passed, totals)))
    print("Load, median first token, median request (ms):", round(rows[0]["load_ms"]),
          round(median(r["first_ms"] for r in rows)), round(median(r["total_ms"] for r in rows)))
    elapsed = sum(r["decode_ms"] for r in rows)
    if elapsed:
        print("Decode tokens/s:", round(1000*sum(max(0, r["tokens"]-1) for r in rows)/elapsed, 2))
    print("Process peak MiB:", round(max(r["peak_kib"] for r in rows)/1024))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path, help="GGUF when rendering, JSONL when scoring")
    parser.add_argument("--render", type=Path, metavar="PATH", help="prompt directory, or file for --image")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--compact", action="store_true", help="alternative short tool menu")
    mode.add_argument("--image", action="store_true", help="single synthetic receipt prompt")
    args = parser.parse_args()
    if args.render:
        render(args.file, args.render, args.compact, args.image)
    elif args.compact or args.image:
        parser.error("prompt options require --render")
    else:
        score(args.file)
