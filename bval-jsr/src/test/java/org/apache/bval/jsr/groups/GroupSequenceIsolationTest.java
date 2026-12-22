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
package org.apache.bval.jsr.groups;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;

import org.apache.bval.jsr.ValidationTestBase;
import org.junit.Test;

/**
 * Additional tests to check the correct processing of {@link GroupSequence}s
 * by the validator.
 * 
 * @author Carlos Vara
 */
public class GroupSequenceIsolationTest extends ValidationTestBase {
    @GroupSequence({ Default.class, GroupA1.class })
    interface DefaultFirst {
    }

    @GroupSequence({ GroupA1.class, Default.class })
    interface DefaultLast {
    }

    static class BothInvalid {
        @NotNull String primary;
        @NotNull(groups = GroupA1.class) String secondary;
    }

    @Test
    public void oppositeSequencesKeepTheirOrderOnTheSameValidator() {
        final BothInvalid bean = new BothInvalid();
        assertEquals(set("primary"), violationPaths(validator.validate(bean, DefaultFirst.class)));
        assertEquals(set("secondary"), violationPaths(validator.validate(bean, DefaultLast.class)));
        assertEquals(set("primary"), violationPaths(validator.validate(bean, DefaultFirst.class)));
    }

    interface G1 {
    }

    interface G2 {
    }

    interface G3 {
    }

    interface G4 {
    }

    @GroupSequence({ G1.class, G2.class, G3.class })
    interface Ascending {
    }

    @GroupSequence({ G2.class, G3.class, G1.class })
    interface Rotated {
    }

    static class OneFieldPerGroup {
        @NotNull(groups = G1.class) String g1;
        @NotNull(groups = G2.class) String g2;
        @NotNull(groups = G3.class) String g3;
        @NotNull(groups = G4.class) String g4;
    }

    /**
     * A failing group ends its sequence even if its violation was already reported by another sequence.
     */
    @Test
    public void sequenceStopsAtFailureAlreadyReportedByAnotherSequence() {
        final OneFieldPerGroup bean = new OneFieldPerGroup();
        bean.g1 = "valid";
        assertEquals(set("g2"), violationPaths(validator.validate(bean, Ascending.class, Rotated.class)));
        assertEquals(set("g2"), violationPaths(validator.validate(bean, Rotated.class, Ascending.class)));
    }

    /**
     * Requests more group combinations than descriptors cache, repeatedly.
     */
    @Test
    public void groupCombinationsBeyondTheCacheLimitAreValidated() {
        final Class<?>[] all = { G1.class, G2.class, G3.class, G4.class };
        final OneFieldPerGroup bean = new OneFieldPerGroup();
        for (int round = 0; round < 2; round++) {
            for (int mask = 1; mask < 1 << all.length; mask++) {
                final Set<Class<?>> groups = new LinkedHashSet<>();
                final Set<String> expected = new HashSet<>();
                for (int i = 0; i < all.length; i++) {
                    if ((mask & 1 << i) != 0) {
                        groups.add(all[i]);
                        expected.add("g" + (i + 1));
                    }
                }
                assertEquals(expected, violationPaths(validator.validate(bean, groups.toArray(new Class<?>[0]))));
            }
        }
    }

    public static class CountingGetters {
        int firstReads;
        int secondReads;
        String first;

        @NotNull(groups = G1.class)
        public String getFirst() {
            firstReads++;
            return first;
        }

        @NotNull(groups = G2.class)
        public String getSecond() {
            secondReads++;
            return null;
        }
    }

    @Test
    public void getterOfLaterGroupIsOnlyReadOnceThatGroupIsReached() {
        final CountingGetters bean = new CountingGetters();
        assertEquals(set("first"), violationPaths(validator.validate(bean, Ascending.class)));
        assertEquals(1, bean.firstReads);
        assertEquals(0, bean.secondReads);

        bean.first = "valid";
        assertEquals(set("second"), violationPaths(validator.validate(bean, Ascending.class)));
        assertEquals(2, bean.firstReads);
        assertEquals(1, bean.secondReads);
    }

    /**
     * When validating the {@link Default} group in a bean whose class doesn't
     * define a {@link GroupSequence}, all the classes in the hierarchy must be
     * checked for group sequence definitions and they must be evaluated in
     * order for the constraints defined on those classes.
     */
    @Test
    public void testGroupSequencesInHierarchyClasses() {
        HolderWithNoGS h = new HolderWithNoGS();

        assertEquals(set("a2", "b2"), violationPaths(validator.validate(h)));

        h.b2 = "good";
        assertEquals(set("a2"), violationPaths(validator.validate(h)));

        h.a2 = "good";
        assertEquals(set("b1"), violationPaths(validator.validate(h)));
    }

    /**
     * When validating the {@link Default} group in a bean whose class defines
     * a group sequence, that group sequence is used for all the constraints.
     */
    @Test
    public void testGroupSequenceOfBeanClass() {
        HolderWithGS h = new HolderWithGS();

        assertEquals(Collections.singleton("a1"), violationPaths(validator.validate(h)));

        h.a1 = "good";
        assertEquals(set("a2", "b2"), violationPaths(validator.validate(h)));

        h.a2 = "good";
        h.b2 = "good";
        assertEquals(Collections.singleton("b1"), violationPaths(validator.validate(h)));
    }

    @SafeVarargs
    private static <T> Set<T> set(T... elements) {
        return new HashSet<T>(Arrays.asList(elements));
    }

    private static Set<String> violationPaths(Set<? extends ConstraintViolation<?>> violations) {
        if (violations == null || violations.isEmpty()) {
            return Collections.emptySet();
        }
        final Set<String> result = new LinkedHashSet<String>(violations.size());
        for (ConstraintViolation<?> constraintViolation : violations) {
            result.add(constraintViolation.getPropertyPath().toString());
        }
        return result;
    }

    @GroupSequence({ GroupA1.class, A.class })
    public static class A {
        @NotNull(groups = { GroupA1.class })
        public String a1;
        @NotNull
        public String a2;
    }

    public interface GroupA1 {
    }

    @GroupSequence({ B.class, GroupB1.class })
    public static class B extends A {
        @NotNull(groups = { GroupB1.class })
        public String b1;
        @NotNull
        public String b2;
    }

    public interface GroupB1 {
    }

    // No group sequence definition
    public static class HolderWithNoGS extends B {
    }

    @GroupSequence({ GroupA1.class, HolderWithGS.class, GroupB1.class })
    public static class HolderWithGS extends B {
    }
}
