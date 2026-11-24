/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.jackrabbit.vault.remoterepository.spi;

import javax.jcr.Repository;
import javax.jcr.RepositoryException;

import java.util.Set;

import org.apache.jackrabbit.vault.fs.api.RepositoryAddress;
import org.apache.jackrabbit.vault.remoterepository.ConnectionOptions;
import org.jetbrains.annotations.NotNull;
import org.osgi.annotation.versioning.ProviderType;

/**
 * SPI for creating a repository instance for a given repository address. Implementations of this interface are discovered via the ServiceLoader mechanism.
 * Consumers must use the {@link org.apache.jackrabbit.vault.remoterepository.RepositoryProvider} class to obtain a repository instance for a given repository address.
 */
@ProviderType
public interface RepositoryFactory {

    /**
     * Returns the set of supported schemes for this repository factory.
     *
     * @return the set of supported schemes for this repository factory.
     */
    public Set<String> getSupportedSchemes();

    /**
     * Creates a repository instance for the given repository address.
     *
     * @param address the repository address
     * @return a repository instance for the given repository address.
     * @throws RepositoryException if an error occurs while creating the repository instance.
     */
    public Repository createRepository(@NotNull RepositoryAddress address, @NotNull ConnectionOptions options)
            throws RepositoryException;
}
