/*
 *  Licensed to the Apache Software Foundation (ASF) under one
 *  or more contributor license agreements.  See the NOTICE file
 *  distributed with this work for additional information
 *  regarding copyright ownership.  The ASF licenses this file
 *  to you under the Apache License, Version 2.0 (the
 *  "License"); you may not use this file except in compliance
 *  with the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.apache.bval.jsr;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.annotation.Documented;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.OverridesAttribute;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.metadata.ConstraintDescriptor;

import org.junit.Before;
import org.junit.Test;

/**
 * Checks that groups are correctly inherited from the root constraint to its
 * compositing constraints.
 * 
 * @author Carlos Vara
 */
public class ConstraintCompositionTest extends ValidationTestBase {

    /** Names of the {@link Fail} constraints evaluated by the current test. */
    private static final List<String> EVALUATED = new ArrayList<>();

    @Before
    public void clearEvaluated() {
        EVALUATED.clear();
    }

    /**
     * Check correct group inheritance on constraint composition on a 1 level
     * hierarchy.
     */
    @Test
    public void test1LevelInheritance() {
        Set<ConstraintViolation<Person>> violations = validator.validate(new Person());

        assertEquals("Wrong number of violations detected", 1, violations.size());
        String msg = violations.iterator().next().getMessage();
        assertEquals("Incorrect violation message", "A person needs a non null name", msg);

        violations = validator.validate(new Person(), Group1.class);
        assertEquals("Wrong number of violations detected", 0, violations.size());
    }

    /**
     * Check correct group inheritance on constraint composition on a 2 level
     * hierarchy.
     */
    @Test
    public void test2LevelInheritance() {
        Set<ConstraintViolation<Man>> violations = validator.validate(new Man());

        assertEquals("Wrong number of violations detected", 0, violations.size());

        violations = validator.validate(new Man(), Group1.class);
        assertEquals("Wrong number of violations detected", 1, violations.size());
        String msg = violations.iterator().next().getMessage();
        assertEquals("Incorrect violation message", "A person needs a non null name", msg);
    }

    /**
     * Checks that the groups() value of the constraint annotations are
     * correctly set to the inherited ones.
     */
    @Test
    public void testAnnotationGroupsAreInherited() {
        // Check that the groups() value is right when querying the metadata
        ConstraintDescriptor<?> manNameDesc = validator.getConstraintsForClass(Man.class)
            .getConstraintsForProperty("name").getConstraintDescriptors().iterator().next();
        ConstraintDescriptor<?> personNameDesc = manNameDesc.getComposingConstraints().iterator().next();
        ConstraintDescriptor<?> notNullDesc = personNameDesc.getComposingConstraints().iterator().next();
        assertEquals("There should only be 1 group", 1, manNameDesc.getGroups().size());
        assertTrue("Group1 should be present", manNameDesc.getGroups().contains(Group1.class));
        assertEquals("There should only be 1 group", 1, personNameDesc.getGroups().size());
        assertTrue("Group1 should be present", personNameDesc.getGroups().contains(Group1.class));
        assertEquals("There should only be 1 group", 1, personNameDesc.getGroups().size());
        assertTrue("Group1 should be present", notNullDesc.getGroups().contains(Group1.class));

        // Check that the groups() value is right when accessing it from an
        // error
        Set<ConstraintViolation<Man>> violations = validator.validate(new Man(), Group1.class);
        Set<Class<?>> notNullGroups = violations.iterator().next().getConstraintDescriptor().getGroups();
        assertEquals("There should only be 1 group", 1, notNullGroups.size());
        assertTrue("Group1 should be the only group", notNullGroups.contains(Group1.class));
    }

    /**
     * Checks that the payload() value of the constraint annotations are
     * correctly set to the inherited ones.
     */
    @Test
    public void testAnnotationPayloadsAreInherited() {
        // Check that the payload() value is right when querying the metadata
        ConstraintDescriptor<?> manNameDesc = validator.getConstraintsForClass(Man.class)
            .getConstraintsForProperty("name").getConstraintDescriptors().iterator().next();
        ConstraintDescriptor<?> personNameDesc = manNameDesc.getComposingConstraints().iterator().next();
        ConstraintDescriptor<?> notNullDesc = personNameDesc.getComposingConstraints().iterator().next();
        assertEquals("There should only be 1 payload class", 1, manNameDesc.getPayload().size());
        assertTrue("Payload1 should be present", manNameDesc.getPayload().contains(Payload1.class));
        assertEquals("There should only be 1 payload class", 1, personNameDesc.getPayload().size());
        assertTrue("Payload1 should be present", personNameDesc.getPayload().contains(Payload1.class));
        assertEquals("There should only be 1 payload class", 1, personNameDesc.getPayload().size());
        assertTrue("Payload1 should be present", notNullDesc.getPayload().contains(Payload1.class));

        // Check that the payload() value is right when accessing it from an
        // error
        Set<ConstraintViolation<Man>> violations = validator.validate(new Man(), Group1.class);
        Set<Class<? extends Payload>> notNullPayload =
            violations.iterator().next().getConstraintDescriptor().getPayload();
        assertEquals("There should only be 1 payload class", 1, notNullPayload.size());
        assertTrue("Payload1 should be the only payload", notNullPayload.contains(Payload1.class));
    }

    /**
     * Checks that {@link OverridesAttribute#constraintIndex()} parsing and
     * applying works.
     */
    @Test
    public void testIndexedOverridesAttributes() {
        Person p = new Person();
        p.name = "valid";

        // With a valid id, no errors expected
        p.id = "1234";
        Set<ConstraintViolation<Person>> constraintViolations = validator.validate(p);
        assertTrue("No violations should be reported on valid id", constraintViolations.isEmpty());

        // With a short id, only 1 error expected
        p.id = "1";
        constraintViolations = validator.validate(p);
        assertEquals("Only 1 violation expected", 1, constraintViolations.size());
        ConstraintViolation<Person> violation = constraintViolations.iterator().next();
        assertEquals("Wrong violation", "Id is too short", violation.getMessage());

        // With a long id, only 1 error expected
        p.id = "loooooong id";
        constraintViolations = validator.validate(p);
        assertEquals("Only 1 violation expected", 1, constraintViolations.size());
        violation = constraintViolations.iterator().next();
        assertEquals("Wrong violation", "Id is too long", violation.getMessage());
    }

    /**
     * Checks that errors are reported correctly when using
     * {@link ReportAsSingleViolation}.
     */
    @Test
    public void testReportAsAsingleViolation() {
        Code c = new Code();
        c.code = "very invalid code";
        Set<ConstraintViolation<Code>> constraintViolations = validator.validate(c);

        // Only 1 error expected
        assertEquals("Only 1 violation expected", 1, constraintViolations.size());
        ConstraintViolation<Code> violation = constraintViolations.iterator().next();
        assertEquals("Wrong violation message", "Invalid code", violation.getMessage());
        assertEquals("Wrong violation type", ElevenDigitsCode.class,
            ((Annotation) violation.getConstraintDescriptor().getAnnotation()).annotationType());
    }

    /**
     * Checks that evaluation of the composing constraints stops at the first
     * failing one when using {@link ReportAsSingleViolation}. Which one is
     * evaluated first is not specified.
     */
    @Test
    public void testReportAsSingleViolationStopsAtFirstFailure() {
        assertViolations(new Object() {
            @FailSingle
            String value;
        }, "single");
        assertEquals("Only 1 composing constraint should be evaluated", 1, EVALUATED.size());
    }

    /**
     * Checks that all composing constraints are evaluated and reported without
     * {@link ReportAsSingleViolation}.
     */
    @Test
    public void testAllComposingConstraintsEvaluatedByDefault() {
        assertViolations(new Object() {
            @FailAll
            String value;
        }, "a", "b");
        assertEquals("Both composing constraints should be evaluated", 2, EVALUATED.size());
    }

    /**
     * Checks that a composing validator is not called, and so cannot throw, for
     * a value another one has already rejected.
     */
    @Test
    public void testReportAsSingleViolationSkipsThrowingValidator() {
        assertViolations(new Object() {
            @FailThenThrowSingle
            String value;
        }, "failThenThrow");
    }

    @Test
    public void testReportAsSingleViolationOnOuterConstraintOnly() {
        assertViolations(new Object() {
            @OuterSingle
            String value;
        }, "outerSingle");
        assertFalse("A composing constraint should be evaluated", EVALUATED.isEmpty());
        assertTrue("Only 1 direct composing constraint should be evaluated: " + EVALUATED,
            EVALUATED.size() == 1 || !EVALUATED.contains("c"));
    }

    @Test
    public void testReportAsSingleViolationOnInnerConstraintOnly() {
        assertViolations(new Object() {
            @OuterAll
            String value;
        }, "single", "c");
        assertTrue("The outer constraint should evaluate all its constraints", EVALUATED.contains("c"));
        assertEquals("The inner constraint should stop at its first failure", 2, EVALUATED.size());
    }

    /**
     * Checks that a composed constraint which has its own validator is reported
     * once, whether its own validator or a composing constraint fails.
     */
    @Test
    public void testReportAsSingleViolationWithOwnValidator() {
        assertViolations(new Object() {
            @OwnValidatorSingle(accept = true)
            String value;
        }, "own");
        assertEquals("Only 1 composing constraint should be evaluated", 1, EVALUATED.size());

        EVALUATED.clear();
        assertViolations(new Object() {
            @OwnValidatorSingle(accept = false)
            String value;
        }, "own");
        assertTrue("At most 1 composing constraint should be evaluated", EVALUATED.size() <= 1);
    }

    private void assertViolations(Object bean, String... messages) {
        List<String> actual = validator.validate(bean).stream().map(ConstraintViolation::getMessage).sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.stream(messages).sorted().collect(Collectors.toList()), actual);
    }

    public static class Person {
        @PersonName
        String name;

        @PersonId
        String id;
    }

    public static class Man {
        @ManName(groups = { Group1.class }, payload = { Payload1.class })
        String name;
    }

    public static class Code {
        @ElevenDigitsCode
        String code;
    }

    @NotNull(message = "A person needs a non null name", groups = { Group1.class }, payload = {})
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE })
    @Retention(RUNTIME)
    public static @interface PersonName {
        String message() default "Wrong person name";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @PersonName(groups = { Group2.class }, payload = { Payload1.class, Payload2.class })
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE })
    @Retention(RUNTIME)
    public static @interface ManName {
        String message() default "Wrong man name";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Size.List({ @Size(min = 3, max = 3, message = "Id is too short"),
        @Size(min = 5, max = 5, message = "Id is too long") })
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE })
    @Retention(RUNTIME)
    public static @interface PersonId {
        String message() default "Wrong person id";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

        @OverridesAttribute(constraint = Size.class, constraintIndex = 0, name = "max")
        int maxSize() default 1000;

        @OverridesAttribute(constraint = Size.class, constraintIndex = 1, name = "min")
        int minSize() default 0;
    }

    @Size(min = 11, max = 11)
    @Pattern(regexp = "\\d*")
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @Documented
    @Target({ METHOD, FIELD, TYPE })
    @Retention(RUNTIME)
    public static @interface ElevenDigitsCode {
        String message() default "Invalid code";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Repeatable(Fail.List.class)
    @Constraint(validatedBy = { FailValidator.class })
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface Fail {
        String message() default "fail";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

        /** Whether to throw if another {@link Fail} constraint has already rejected the value. */
        boolean throwIfRejected() default false;

        @Documented
        @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
        @Retention(RUNTIME)
        @interface List {
            Fail[] value();
        }
    }

    @Fail(message = "a")
    @Fail(message = "b")
    @ReportAsSingleViolation
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface FailSingle {
        String message() default "single";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Fail(message = "a")
    @Fail(message = "b")
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface FailAll {
        String message() default "all";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @FailAll
    @Fail(message = "c")
    @ReportAsSingleViolation
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface OuterSingle {
        String message() default "outerSingle";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @FailSingle
    @Fail(message = "c")
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface OuterAll {
        String message() default "outerAll";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Fail(message = "a")
    @Fail(message = "b")
    @ReportAsSingleViolation
    @Constraint(validatedBy = { OwnValidator.class })
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface OwnValidatorSingle {
        String message() default "own";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

        boolean accept();
    }

    @Fail(message = "a", throwIfRejected = true)
    @Fail(message = "b", throwIfRejected = true)
    @ReportAsSingleViolation
    @Constraint(validatedBy = {})
    @Documented
    @Target({ METHOD, FIELD, TYPE, ANNOTATION_TYPE })
    @Retention(RUNTIME)
    public static @interface FailThenThrowSingle {
        String message() default "failThenThrow";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class FailValidator implements ConstraintValidator<Fail, Object> {
        private Fail annotation;

        @Override
        public void initialize(Fail annotation) {
            this.annotation = annotation;
        }

        @Override
        public boolean isValid(Object value, ConstraintValidatorContext context) {
            if (annotation.throwIfRejected() && !EVALUATED.isEmpty()) {
                throw new IllegalStateException("value was already rejected by " + EVALUATED);
            }
            EVALUATED.add(annotation.message());
            return false;
        }
    }

    public static class OwnValidator implements ConstraintValidator<OwnValidatorSingle, Object> {
        private boolean accept;

        @Override
        public void initialize(OwnValidatorSingle annotation) {
            accept = annotation.accept();
        }

        @Override
        public boolean isValid(Object value, ConstraintValidatorContext context) {
            return accept;
        }
    }

    public static interface Group1 {
    }

    public static interface Group2 {
    }

    public static class Payload1 implements Payload {
    }

    public static class Payload2 implements Payload {
    }

}
