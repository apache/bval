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
## BVal performance

Base `{base:.8}` → New `{head:.8}` · Hibernate Validator (HV) {version} · JDK {jdk}

**New vs HV** compares new BVal with Hibernate Validator, using HV as the baseline.

*Italic deltas* mean the JMH confidence intervals overlap. **Bold deltas** mean they are separate. Plain deltas mean an interval is unavailable.

### Throughput (ops/s, higher is better)

{throughput}

### Allocation per validation (B/op, lower is better)

{allocation}

<details>
<summary>Allocation rate (MB/sec)</summary>

Faster validation can increase the allocation rate even when each validation allocates less.

{rate}

</details>
