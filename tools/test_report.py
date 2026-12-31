# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Prints how many Kotlin tests ran, and for each failed one a single line, from Gradle's reports: test_report.py core/jvmTest ..."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = "io.github.alexschmitz222.detective."
ROOT = Path(__file__).resolve().parent.parent
bad = False
for name in sys.argv[1:]:
    module, task = name.split("/")
    suites = [ET.parse(r).getroot() for r in sorted((ROOT / module / "build/test-results" / task).glob("*.xml"))]
    failed = 0
    for case in (c for s in suites for c in s.iter("testcase")):
        failure = case.find("failure")
        if failure is None:
            continue
        failed += 1
        where = next((line.split("(")[-1].rstrip(")") for line in (failure.text or "").splitlines() if HERE in line and "Test" in line and "at " in line), "")
        message = (failure.get("message") or "").split("AssertionFailedError: ")[-1].replace("\n", " ")
        print(f"FAILED {case.get('classname').split('.')[-1]} > {case.get('name')} ({where}): {message[:300]}", file=sys.stderr)
    count = sum(int(s.get("tests")) for s in suites)
    print(f"{name}: {count} tests in {len(suites)} classes, {failed} failed")
    # Without a report nothing was tested.
    bad = bad or failed > 0 or count == 0
sys.exit(1 if bad else 0)
