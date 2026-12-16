#!/usr/bin/env python3
"""Summarise a bench CSV (pulled from the device) per pipeline and per category. Counts, not just rates."""
import csv, sys
from collections import Counter, defaultdict

rows = list(csv.DictReader(open(sys.argv[1])))
pipes = sorted({r["pipeline"] for r in rows})
pos = lambda r: r["truth"] != ""
print(f"cases: {len(rows)//len(pipes)}  (answerable {sum(1 for r in rows if pos(r))//len(pipes)}, must-refuse {sum(1 for r in rows if not pos(r))//len(pipes)})\n")
print("pipe | correct (answerable) | wrong answers (all) | false refusals | correct refusals | precision | mean OCR calls")
for p in pipes:
    rs = [r for r in rows if r["pipeline"] == p]
    c = Counter(r["outcome"] for r in rs)
    answered = c["correct"] + c["wrong"]
    prec = f"{c['correct']}/{answered}" if answered else "n/a"
    calls = sum(int(r["ocr_calls"]) for r in rs) / len(rs)
    print(f"{p:4} | {c['correct']:3}/{sum(1 for r in rs if pos(r)):3} | {c['wrong']:3} | {c['false_refusal']:3} | {c['correct_refusal']:3}/{sum(1 for r in rs if not pos(r)):3} | {prec} | {calls:.2f}")
print("\nper category (correct+correct_refusal / n):")
by = defaultdict(lambda: defaultdict(Counter))
for r in rows: by[r["category"]][r["pipeline"]][r["outcome"]] += 1
for cat in sorted(by):
    cells = []
    for p in pipes:
        c = by[cat][p]; n = sum(c.values())
        cells.append(f"{p}:{c['correct']+c['correct_refusal']}/{n}" + (f" W{c['wrong']}" if c['wrong'] else ""))
    print(f"  {cat:18} " + "  ".join(cells))
print("\nC vs D disagreements:")
byc = defaultdict(dict)
for r in rows: byc[r["case"]][r["pipeline"]] = r
for k, d in byc.items():
    if "C" in d and "D" in d and d["C"]["answer"] != d["D"]["answer"]:
        print(f"  {k}: truth={d['C']['truth'] or '-'} C={d['C']['answer'] or '-'} D={d['D']['answer'] or '-'} {d['D']['note']}")
