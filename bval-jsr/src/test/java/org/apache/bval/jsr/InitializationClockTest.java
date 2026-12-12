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
import static org.junit.Assert.assertTrue;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.ClockProvider;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ConstraintValidatorInitializationContext;
import jakarta.validation.Payload;
import jakarta.validation.Validation;
import jakarta.validation.ValidationException;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorContext;
import jakarta.validation.metadata.ConstraintDescriptor;

import org.junit.Test;

public class InitializationClockTest extends ValidationTestBase {
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = ClockCheck.class)
    public @interface CheckClock {
        String message() default "Wrong clock provider";
        Class<?>[] groups() default {};
        Class<? extends Payload>[] payload() default {};
    }

    @FunctionalInterface
    public interface Probe {
        void accept(ConstraintValidatorInitializationContext context);
    }

    public static class ClockCheck implements ConstraintValidator<CheckClock, Probe> {
        private ClockProvider provider;
        private ConstraintValidatorInitializationContext initializationContext;

        @Override
        public void initialize(ConstraintDescriptor<CheckClock> descriptor, ConstraintValidatorInitializationContext context) {
            assertSame(context, context.unwrap(ConstraintValidatorInitializationContext.class));
            assertThrows(ValidationException.class, () -> context.unwrap(String.class));
            provider = context.getClockProvider();
            initializationContext = context;
        }

        @Override
        public boolean isValid(Probe check, ConstraintValidatorContext context) {
            check.accept(initializationContext);
            return provider == initializationContext.getClockProvider() && provider == context.getClockProvider();
        }
    }

    public static class Bean {
        @CheckClock
        Probe first;

        @CheckClock
        Probe second;

        Bean(Probe probe) {
            first = second = probe;
        }
    }

    private ConstraintValidatorInitializationContext checkContext(Validator validator, ClockProvider expected) {
        final List<ConstraintValidatorInitializationContext> contexts = new ArrayList<>();
        assertTrue(validator.validate(new Bean(contexts::add)).isEmpty());
        assertEquals(2, contexts.size());
        assertSame(contexts.get(0), contexts.get(1));
        assertSame(expected, contexts.get(0).getClockProvider());
        return contexts.get(0);
    }

    @Test
    public void customClockDoesNotPopulateTheSharedCache() {
        try (var isolatedFactory = Validation.buildDefaultValidatorFactory()) {
            final ClockProvider clock = Clock::systemUTC;
            final Validator custom = isolatedFactory.usingContext().clockProvider(clock).getValidator();
            final ConstraintValidatorInitializationContext local = checkContext(custom, clock);
            checkContext(isolatedFactory.getValidator(), isolatedFactory.getClockProvider());
            assertSame(local, checkContext(custom, clock));
        }
    }

    @Test
    public void sharesInitializationContextWithinEachCache() {
        final ValidatorContext builder = factory.usingContext();
        final ClockProvider defaultClock = factory.getClockProvider();
        final ConstraintValidatorInitializationContext shared = checkContext(builder.getValidator(), defaultClock);

        final ClockProvider first = Clock::systemUTC;
        final ClockProvider second = Clock::systemDefaultZone;
        final Validator one = builder.clockProvider(first).getValidator();
        final Validator two = factory.usingContext().clockProvider(second).getValidator();
        checkContext(one, first);
        checkContext(two, second);
        checkContext(one, first);
        assertSame(shared, checkContext(validator, defaultClock));
        assertSame(shared, checkContext(builder.clockProvider(null).getValidator(), defaultClock));
    }
}
