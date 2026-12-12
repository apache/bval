#
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
#
#   http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
#

"""Render JMH results to stdout or one Markdown file per commit."""

import json
import math
from pathlib import Path
import re
import sys

TEMPLATE = Path(__file__).with_suffix(".md").read_text().split("-->", 1)[1].lstrip()


def delta(value, reference):
    if reference == 0:
        return "—"
    change = round((value / reference - 1) * 100, 1)
    return f"{change:+.1f}%" if change else "0.0%"


def table(before, after, hv, unit):
    rows = ["| Scenario | Base BVal | New BVal | New vs base | HV | New vs HV |",
            "| :--- | ---: | ---: | ---: | ---: | ---: |"]
    for name in sorted(before):
        old, new, other = before[name][unit], after[name][unit], hv[name][unit]
        rows.append(f"| {name} | {old:,.1f} | {new:,.1f} | {delta(new, old)} "
                    f"| {other:,.1f} | {delta(new, other)} |")
    return "\n".join(rows)


def measurements(entries, provider):
    rows = {}
    for entry in entries:
        if entry["params"]["provider"] != provider:
            continue
        name = entry["benchmark"].split(".")[-1]
        if not re.fullmatch("[a-zA-Z0-9]{1,64}", name) or name in rows:
            raise ValueError("Invalid or duplicate scenario")
        gc = entry["secondaryMetrics"]
        metrics = entry["primaryMetric"], gc["gc.alloc.rate.norm"], gc["gc.alloc.rate"]
        rows[name] = {m["scoreUnit"]: m["score"] for m in metrics}
        if not all(math.isfinite(value) and value >= 0 for value in rows[name].values()):
            raise ValueError("Invalid JMH score")
    return rows


def report(directory, base, head):
    baseline = json.loads((directory / f"{base}.json").read_text())
    candidate = json.loads((directory / f"{head}.json").read_text())
    before = measurements(baseline, "bval")
    after = measurements(candidate, "bval")
    hv = measurements(candidate, "hibernate")
    if not before or not (before.keys() == after.keys() == hv.keys()):
        raise ValueError("Expected the same scenarios for both revisions and Hibernate Validator")

    jdk = baseline[0]["jdkVersion"]
    if any(entry["jdkVersion"] != jdk for entry in baseline + candidate):
        raise ValueError("JDK versions must match")
    version = (directory / f"{head}.hv").read_text().strip()
    if not all(re.fullmatch("[A-Za-z0-9.+-]{1,48}", v) for v in (version, jdk)):
        raise ValueError("Invalid version")
    return TEMPLATE.format(base=base, head=head, version=version, jdk=jdk,
                           throughput=table(before, after, hv, "ops/s"),
                           allocation=table(before, after, hv, "B/op"),
                           rate=table(before, after, hv, "MB/sec"))


def render(directory, output=None):
    revisions = (directory / "revisions").read_text().splitlines()
    if len(revisions) < 2 or not all(re.fullmatch("[0-9a-f]{40}", sha) for sha in revisions):
        raise ValueError("Invalid revision list")
    targets = directory / "candidates"
    candidates = set(targets.read_text().splitlines()) if targets.exists() else set(revisions)
    if output:
        output.mkdir(exist_ok=True)
    for base, head in zip(revisions, revisions[1:]):
        if head not in candidates:
            continue
        body = report(directory, base, head)
        if output:
            (output / f"{head}.md").write_text(body)
        else:
            print(body)


if __name__ == "__main__":
    render(Path(sys.argv[1]), Path(sys.argv[2]) if len(sys.argv) > 2 else None)
