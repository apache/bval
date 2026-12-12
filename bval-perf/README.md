<!---
 Licensed to the Apache Software Foundation (ASF) under one
 or more contributor license agreements.  See the NOTICE file
 distributed with this work for additional information
 regarding copyright ownership.  The ASF licenses this file
 to you under the Apache License, Version 2.0 (the
 "License"); you may not use this file except in compliance

   http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing,
 software distributed under the License is distributed on an
 "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 KIND, either express or implied.  See the License for the
 specific language governing permissions and limitations
 under the License.
-->

# BVal performance comparisons

[BVal CI](../.github/workflows/bval-ci.yml) calls the [performance workflow](../.github/workflows/performance.yml)
after the JDK 17, 21 and 25 builds all pass. It runs six JMH scenarios on one
JDK 21 runner. Benchmark failures do not fail CI. Manual CI runs skip benchmarks.

PRs compare the merge base with the PR head. Pushes to
`master` and `bval-*` compare each new first-parent commit with its parent.
New branches and force pushes without an ancestor baseline compare the tip
with its parent. Documentation-only changes, Dependabot PRs and Dependabot
updates on push are skipped. A Dependabot commit can still serve as the
baseline for the next human commit.

The [report](../.github/performance/report.md) compares the new BVal results
with both the baseline and the Hibernate Validator version resolved by Maven.
Both deltas use `(new BVal / reference - 1) × 100`. The reference is base BVal
for **New vs base** and Hibernate Validator for **New vs HV**. Higher throughput
and fewer bytes per validation are better. Faster validation can increase
allocation per second. Small differences can come from runner noise.

Both delta columns use each metric's JMH `scoreConfidence` bounds. Deltas
appear in *italics* when the intervals overlap or touch, in **bold** when
they are separate and in plain text when either interval is unavailable.
This is a visual guide. Interval overlap alone cannot establish whether a
change is statistically significant.

To preview the comment, extract the workflow's JMH artifact into `results/`
and run `python3 .github/performance/report.py results`. Add an output
directory as the second argument to write one Markdown file per commit.
The [publisher](../.github/workflows/performance-comment.yml) uses GitHub CLI
to post or update these files as comments. The benchmark workflow stays read-only.
