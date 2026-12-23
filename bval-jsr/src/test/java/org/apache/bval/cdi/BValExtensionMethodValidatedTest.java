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
package org.apache.bval.cdi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.util.Enumeration;

import jakarta.inject.Inject;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.executable.ExecutableType;
import jakarta.validation.executable.ValidateOnExecution;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit.Arquillian;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(Arquillian.class)
public class BValExtensionMethodValidatedTest {
    @Inject
    private BValExtension extension;

    @Deployment
    public static JavaArchive createDeployment() {
        return ShrinkWrap.create(JavaArchive.class).addClasses(DefaultService.class, GetterService.class);
    }

    @Test
    public void nonGetterIsValidatedByDefault() throws Exception {
        assertTrue(isMethodValidated(DefaultService.class, "find"));
    }

    @Test
    public void getterIsNotValidatedByDefault() throws Exception {
        assertFalse(isMethodValidated(DefaultService.class, "getName"));
    }

    @Test
    public void implicitOnGetterIsValidated() throws Exception {
        assertTrue(isMethodValidated(DefaultService.class, "getImplicit"));
    }

    @Test
    public void noneOnNonGetterIsNotValidated() throws Exception {
        assertFalse(isMethodValidated(DefaultService.class, "none"));
    }

    @Test
    public void classLevelGetterMethodsValidatesOnlyGetters() throws Exception {
        assertTrue(isMethodValidated(GetterService.class, "getName"));
        assertFalse(isMethodValidated(GetterService.class, "find"));
    }

    @Test
    public void nothingIsValidatedIfExecutableValidationIsDisabled() throws Exception {
        final BValExtension disabled = newExtension("sample-validation-executable-disabled.xml");

        assertFalse(disabled.isMethodValidated(DefaultService.class, DefaultService.class.getMethod("find")));
        assertFalse(disabled.isMethodValidated(DefaultService.class, DefaultService.class.getMethod("getImplicit")));
        assertFalse(disabled.isMethodValidated(GetterService.class, GetterService.class.getMethod("getName")));
    }

    private boolean isMethodValidated(final Class<?> type, final String method) throws Exception {
        return extension.isMethodValidated(type, type.getMethod(method));
    }

    private static BValExtension newExtension(final String validationXml) {
        final Thread thread = Thread.currentThread();
        final ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(new ClassLoader(original) {
            @Override
            public Enumeration<URL> getResources(final String name) throws IOException {
                return super.getResources("META-INF/validation.xml".equals(name) ? validationXml : name);
            }
        });
        try {
            return new BValExtension();
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    public static class DefaultService {
        @NotNull
        public String find() {
            return null;
        }

        @NotNull
        public String getName() {
            return null;
        }

        @NotNull
        @ValidateOnExecution(type = ExecutableType.IMPLICIT)
        public String getImplicit() {
            return null;
        }

        @NotNull
        @ValidateOnExecution(type = ExecutableType.NONE)
        public String none() {
            return null;
        }
    }

    @ValidateOnExecution(type = ExecutableType.GETTER_METHODS)
    public static class GetterService {
        @NotNull
        public String find() {
            return null;
        }

        @NotNull
        public String getName() {
            return null;
        }
    }
}
