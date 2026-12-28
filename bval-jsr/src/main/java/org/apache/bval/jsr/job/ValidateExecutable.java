/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.apache.bval.jsr.job;

import java.lang.annotation.ElementType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Function;

import jakarta.validation.Path;
import jakarta.validation.Path.Node;
import jakarta.validation.metadata.ExecutableDescriptor;

import org.apache.bval.jsr.ApacheFactoryContext;
import org.apache.bval.jsr.descriptor.BeanD;
import org.apache.bval.jsr.descriptor.DescriptorManager;
import org.apache.bval.jsr.metadata.Meta;
import org.apache.bval.jsr.util.NodeImpl;
import org.apache.bval.jsr.util.PathImpl;
import org.apache.bval.util.Exceptions;
import org.apache.bval.util.Validate;

public abstract class ValidateExecutable<E extends Executable, T> extends ValidationJob<T> {
    private static final Function<Method, Path.Node> METHOD_NODE =
        m -> new NodeImpl.MethodNodeImpl(m.getName(), Arrays.asList(m.getParameterTypes()));

    private static final Function<Constructor<?>, Path.Node> CONSTRUCTOR_NODE =
        c -> new NodeImpl.ConstructorNodeImpl(c.getDeclaringClass().getSimpleName(),
            Arrays.asList(c.getParameterTypes()));

    protected final E executable;

    private final Function<E, Path.Node> executableNode;
    private PathImpl basePath;
    private ExecutableDescriptor executableDescriptor;
    private boolean described;

    @SuppressWarnings("unchecked")
    public ValidateExecutable(ApacheFactoryContext validatorContext, Class<?>[] groups, Meta<E> meta) {
        super(validatorContext, groups);
        this.executable = Validate.notNull(meta, IllegalArgumentException::new, "meta").getHost();

        switch (meta.getElementType()) {
        case CONSTRUCTOR:
            executableNode = (Function<E, Node>) CONSTRUCTOR_NODE;
            break;
        case METHOD:
            executableNode = (Function<E, Node>) METHOD_NODE;
            break;
        default:
            throw Exceptions.create(IllegalArgumentException::new, "Unsupported %s: %s",
                ElementType.class.getSimpleName(), meta);
        }
    }

    protected PathImpl createBasePath() {
        if (basePath == null) {
            basePath = PathImpl.create();
            basePath.addNode(executableNode.apply(executable));
        }
        return PathImpl.copy(basePath);
    }

    /**
     * Get the descriptor of {@link #executable}, computed once per job.
     *
     * @return {@link ExecutableDescriptor} or {@code null} if the executable is not constrained
     */
    protected final ExecutableDescriptor getExecutableDescriptor() {
        if (!described) {
            executableDescriptor = describe();
            described = true;
        }
        return executableDescriptor;
    }

    protected abstract ExecutableDescriptor describe();

    /**
     * Describe {@link #executable} as a method of {@code object}, sharing the descriptor of a proxied class among its
     * proxies.
     *
     * @param object
     * @return {@link ExecutableDescriptor} or {@code null} if the method is not constrained
     */
    final ExecutableDescriptor describeMethodOf(Object object) {
        final DescriptorManager descriptorManager = validatorContext.getDescriptorManager();
        BeanD<?> bean = descriptorManager.getBeanDescriptorForRuntimeClass(object.getClass());
        if (!executable.getDeclaringClass().isAssignableFrom(bean.getElementClass())) {
            // unwrapping lost the type declaring the method, e.g. the interface of a lambda
            bean = (BeanD<?>) descriptorManager.getBeanDescriptor(object.getClass());
        }
        return bean.getConstraintsForExecutable(executable);
    }
}