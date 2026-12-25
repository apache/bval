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
package org.apache.bval.jsr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.GroupSequence;
import jakarta.validation.Path;
import jakarta.validation.TraversableResolver;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.junit.Test;

/**
 * Validate single properties constrained on both the field and the getter (BVAL-233).
 */
public class ComposedPropertyTest extends ValidationTestBase {

    public interface First {
    }

    public interface Second {
    }

    @GroupSequence({ First.class, Second.class })
    public interface Ordered {
    }

    public static class Person {
        @NotNull(message = "field")
        @Pattern(regexp = "[a-z]*", message = "field")
        private String name;

        int reads;

        Person(String name) {
            this.name = name;
        }

        @Size(min = 3, message = "getter")
        public String getName() {
            reads++;
            return name;
        }
    }

    public static class Holder {
        @NotNull(message = "field")
        private Person person;

        @NotNull(message = "field")
        private List<@NotNull(message = "field element") Person> list;

        @NotNull(message = "field")
        private Map<String, Person> map;

        Holder(Person person) {
            this.person = person;
            this.list = Collections.singletonList(person);
            this.map = Collections.singletonMap("key", person);
        }

        @Valid
        public Person getPerson() {
            return person;
        }

        @Size(min = 2, message = "getter")
        public List<@Valid Person> getList() {
            return list;
        }

        @Size(min = 2, message = "getter")
        public Map<String, @Valid Person> getMap() {
            return map;
        }
    }

    public static class ContainerElements {
        @NotEmpty(message = "field")
        private List<@NotNull(message = "field element") String> strings;

        ContainerElements(String... strings) {
            this.strings = Arrays.asList(strings);
        }

        @Size(max = 2, message = "getter")
        public List<@Size(min = 3, message = "getter element") String> getStrings() {
            return strings;
        }
    }

    public static class DifferentTypes {
        @Size(min = 3, message = "field")
        private String name;

        DifferentTypes(String name) {
            this.name = name;
        }

        @NotNull(message = "getter")
        public Optional<@Pattern(regexp = "[a-z]*", message = "getter element") String> getName() {
            return Optional.ofNullable(name);
        }
    }

    public static class Grouped {
        @Size(min = 3, message = "field first", groups = First.class)
        @Pattern(regexp = "[a-z]*", message = "field second", groups = Second.class)
        private String fieldFirst;

        @Size(min = 3, message = "field second", groups = Second.class)
        private String getterFirst;

        Grouped(String value) {
            this.fieldFirst = value;
            this.getterFirst = value;
        }

        @Pattern(regexp = "[a-z]*", message = "getter second", groups = Second.class)
        public String getFieldFirst() {
            return fieldFirst;
        }

        @Pattern(regexp = "[a-z]*", message = "getter first", groups = First.class)
        public String getGetterFirst() {
            return getterFirst;
        }
    }

    @GroupSequence({ First.class, Redefined.class })
    public static class Redefined {
        @Size(min = 3, message = "field", groups = First.class)
        private String name;

        Redefined(String name) {
            this.name = name;
        }

        @Pattern(regexp = "[a-z]*", message = "getter")
        public String getName() {
            return name;
        }
    }

    @Test
    public void testBothPartsAreValidated() {
        assertProperty(new Person(null), "name", "name: field");
        assertProperty(new Person("ab"), "name", "name: getter");
        assertProperty(new Person("A"), "name", "name: field", "name: getter");
        assertProperty(new Person("abc"), "name");

        assertValue(Person.class, "name", null, "name: field");
        assertValue(Person.class, "name", "ab", "name: getter");
        assertValue(Person.class, "name", "A", "name: field", "name: getter");
        assertValue(Person.class, "name", "abc");
    }

    @Test
    public void testViolationProperties() {
        final Person person = new Person("A");
        final Holder holder = new Holder(person);
        for (ConstraintViolation<Holder> v : validator.validateProperty(holder, "person.name")) {
            assertSame(holder, v.getRootBean());
            assertSame(person, v.getLeafBean());
            assertEquals("A", v.getInvalidValue());
        }
    }

    @Test
    public void testGetterIsReadOnce() {
        final Person person = new Person("ab");
        validator.validateProperty(person, "name");
        assertEquals(1, person.reads);
    }

    @Test
    public void testNestedPaths() {
        final Holder holder = new Holder(new Person("A"));
        for (String path : Arrays.asList("person", "list[0]", "map[key]")) {
            assertProperty(holder, path + ".name", path + ".name: field", path + ".name: getter");
            assertValue(Holder.class, path + ".name", "A", path + ".name: field", path + ".name: getter");
        }
        assertProperty(new Holder(new Person("abc")), "person.name");
    }

    /**
     * As for properties constrained in one place only, the value counts as {@code null}.
     */
    @Test
    public void testNestedPathThroughNull() {
        assertProperty(new Holder(null), "person.name", "person.name: field");
    }

    @Test
    public void testCascade() {
        final Holder holder = new Holder(new Person("A"));
        // @Valid is not honored
        assertProperty(holder, "person");
        assertProperty(holder, "list", "list: getter");
        assertValue(Holder.class, "person", new Person("A"));
        assertProperty(new Holder(null), "person", "person: field");

        final CascadingPropertyValidator cascading = validator.unwrap(CascadingPropertyValidator.class);
        assertViolations(cascading.validateProperty(holder, "person", true), "person.name: field",
            "person.name: getter");
        assertViolations(cascading.validateValue(Holder.class, "person", new Person("A"), true),
            "person.name: field", "person.name: getter");
    }

    @Test
    public void testContainerElements() {
        final String[] expected = { "strings: getter", "strings[0].<list element>: getter element",
            "strings[1].<list element>: field element" };
        final ContainerElements bean = new ContainerElements("a", null, "abc");
        assertViolations(validator.validate(bean), expected);
        assertProperty(bean, "strings", expected);
        assertValue(ContainerElements.class, "strings", bean.strings, expected);
    }

    @Test
    public void testDifferentTypes() {
        final DifferentTypes bean = new DifferentTypes("A");
        final Set<String> expected = describe(validator.validate(bean));
        assertEquals(2, expected.size());
        assertEquals(expected, describe(validator.validateProperty(bean, "name")));

        // only a part that can hold the value applies
        assertValue(DifferentTypes.class, "name", "A", "name: field");
        assertEquals(1, validator.validateValue(DifferentTypes.class, "name", Optional.of("A")).size());
        assertValue(DifferentTypes.class, "name", null, "name: getter");
        assertThrows(IllegalArgumentException.class,
            () -> validator.validateValue(DifferentTypes.class, "name", 1));
    }

    @Test
    public void testGroups() {
        final Grouped bean = new Grouped("A");
        assertProperty(bean, "fieldFirst");
        assertProperty(bean, "fieldFirst", First.class, "fieldFirst: field first");
        assertProperty(bean, "fieldFirst", Second.class, "fieldFirst: field second", "fieldFirst: getter second");
    }

    @Test
    public void testGroupSequence() {
        final Grouped bean = new Grouped("A");
        assertProperty(bean, "fieldFirst", Ordered.class, "fieldFirst: field first");
        assertProperty(bean, "getterFirst", Ordered.class, "getterFirst: getter first");
        assertProperty(new Grouped("ABC"), "fieldFirst", Ordered.class, "fieldFirst: field second",
            "fieldFirst: getter second");
        assertViolations(validator.validateValue(Grouped.class, "fieldFirst", "A", Ordered.class),
            "fieldFirst: field first");
    }

    @Test
    public void testRedefinedDefaultGroup() {
        assertProperty(new Redefined("A"), "name", "name: field");
        assertProperty(new Redefined("ABC"), "name", "name: getter");
        assertValue(Redefined.class, "name", "A", "name: field");
        assertValue(Redefined.class, "name", "ABC", "name: getter");
    }

    @Test
    public void testTraversableResolver() {
        final List<ElementType> reachable = new ArrayList<>(Arrays.asList(ElementType.FIELD, ElementType.METHOD));
        final List<ElementType> calls = new ArrayList<>();
        final Validator v = factory.usingContext().traversableResolver(new TraversableResolver() {
            @Override
            public boolean isReachable(Object o, Path.Node property, Class<?> rootType, Path path, ElementType type) {
                calls.add(type);
                return reachable.contains(type);
            }

            @Override
            public boolean isCascadable(Object o, Path.Node property, Class<?> rootType, Path path,
                ElementType type) {
                return true;
            }
        }).getValidator();

        assertViolations(v.validateProperty(new Person("A"), "name"), "name: field", "name: getter");
        assertEquals(Arrays.asList(ElementType.FIELD, ElementType.METHOD), calls);

        reachable.remove(ElementType.FIELD);
        assertViolations(v.validate(new Person("A")), "name: getter");
        assertViolations(v.validateProperty(new Person("A"), "name"), "name: getter");
        assertViolations(v.validateValue(Person.class, "name", "A"), "name: getter");

        reachable.clear();
        assertViolations(v.validateProperty(new Person("A"), "name"));
    }

    private <T> void assertProperty(T bean, String property, String... expected) {
        assertViolations(validator.validateProperty(bean, property), expected);
    }

    private <T> void assertProperty(T bean, String property, Class<?> group, String... expected) {
        assertViolations(validator.validateProperty(bean, property, group), expected);
    }

    private <T> void assertValue(Class<T> type, String property, Object value, String... expected) {
        assertViolations(validator.validateValue(type, property, value), expected);
    }

    private static <T> void assertViolations(Set<ConstraintViolation<T>> violations, String... expected) {
        assertEquals(violations.toString(), expected.length, violations.size());
        assertEquals(Arrays.stream(expected).collect(Collectors.toSet()), describe(violations));
    }

    private static <T> Set<String> describe(Set<ConstraintViolation<T>> violations) {
        return violations.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).collect(Collectors.toSet());
    }
}
