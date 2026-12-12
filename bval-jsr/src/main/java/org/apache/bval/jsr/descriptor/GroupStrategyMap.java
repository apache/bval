/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.bval.jsr.descriptor;

import java.util.Arrays;
import java.util.function.Function;

import org.apache.bval.jsr.groups.GroupStrategy;

/**
 * Cache a few common strategies per descriptor without retaining every combination of requested groups.
 * Published arrays are never mutated. Concurrent misses can lose an entry, which only costs a recomputation.
 */
final class GroupStrategyMap<V> {
    private static final int MAX_ENTRIES = 8;
    private static final Object[] EMPTY = {};

    private final Function<GroupStrategy, V> compute;
    /** Alternating strategy and result pairs. */
    private volatile Object[] entries = EMPTY;

    GroupStrategyMap(Function<GroupStrategy, V> compute) {
        this.compute = compute;
    }

    @SuppressWarnings("unchecked")
    V get(GroupStrategy groups) {
        final Object[] snapshot = entries;
        for (int i = 0; i < snapshot.length; i += 2) {
            if (snapshot[i] == groups || groups.equals(snapshot[i])) {
                return (V) snapshot[i + 1];
            }
        }
        return compute(groups, snapshot);
    }

    private V compute(GroupStrategy groups, Object[] snapshot) {
        final V result = compute.apply(groups);
        if (snapshot.length < 2 * MAX_ENTRIES) {
            final Object[] copy = Arrays.copyOf(snapshot, snapshot.length + 2);
            copy[snapshot.length] = groups;
            copy[snapshot.length + 1] = result;
            entries = copy;
        }
        return result;
    }
}
