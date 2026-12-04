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
package org.apache.jackrabbit.vault.validation.spi.util;

import javax.jcr.NamespaceException;
import javax.jcr.RepositoryException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.jackrabbit.commons.cnd.ParseException;
import org.apache.jackrabbit.jcr2spi.nodetype.NodeTypeDefinitionProvider;
import org.apache.jackrabbit.spi.Name;
import org.apache.jackrabbit.spi.QNodeDefinition;
import org.apache.jackrabbit.spi.QNodeTypeDefinition;
import org.apache.jackrabbit.spi.commons.conversion.IllegalNameException;
import org.apache.jackrabbit.spi.commons.nodetype.compact.CompactNodeTypeDefWriter;
import org.apache.jackrabbit.vault.validation.spi.impl.StandaloneManagerProvider;
import org.jetbrains.annotations.NotNull;
import org.osgi.annotation.versioning.ProviderType;

/**
 * Writes a filtered compact namespace and node type definition (CND) file containing only the node types specified by their JCR names.
 * This works without an underlying JCR repository and uses {@link StandaloneManagerProvider} to manage node types and namespaces.
 * Non-standard namespaces and node types must be registered via {@link #registerNodeTypes(Reader)} before writing the filtered CND.
 *
 * This is currently not used by the validator but is provided for external use cases because only the validator can manage
 * namespace/node types standalone.
 * @since 4.4.0
 * @see <a href="https://jackrabbit.apache.org/jcr/node-type-notation.html">Compact Node Type Definition Notation</a>
 */
@ProviderType
public final class StandaloneCndWriter {

    private final StandaloneManagerProvider managerProvider;

    public StandaloneCndWriter() throws IOException, RepositoryException, ParseException {
        this.managerProvider = new StandaloneManagerProvider();
    }

    /**
     * Registers node types and namespaces from a CND file.
     * @param cndReader the reader to read the CND from
     * @throws IOException if an I/O error occurs
     * @throws RepositoryException if a repository error occurs
     * @throws ParseException if a parse error occurs
     */
    public void registerNodeTypes(@NotNull Reader cndReader) throws IOException, RepositoryException, ParseException {
        managerProvider.registerNodeTypes(cndReader);
    }

    private Collection<QNodeTypeDefinition> resolveNodeTypesFromJcrNames(Collection<String> nodeTypeNames) {
        return nodeTypeNames.stream()
                .map(nameString -> {
                    try {
                        return managerProvider.getNameResolver().getQName(nameString);
                    } catch (IllegalNameException | NamespaceException e) {
                        throw new IllegalStateException("Cannot get expanded name for type " + nameString, e);
                    }
                })
                .map(name -> {
                    try {
                        return managerProvider.getNodeTypeDefinitionProvider().getNodeTypeDefinition(name);
                    } catch (RepositoryException e) {
                        throw new IllegalStateException("RepositoryException ", e);
                    }
                })
                .collect(Collectors.toList());
    }

    /**
     * Writes a filtered CND file containing only the node types specified by their JCR names.
     * This requires previously registering all non-default node types via {@link #registerNodeTypes(Reader)}.
     * The emitted CND will not contain any default node types (e.g. nt:base, mix:referenceable, etc.) even if they are referenced by the specified node types.
     * @param nodeTypeNames the JCR names of the node types to write
     * @param writer the writer to write the CND to
     * @return the number of written node types
     * @throws IOException if an I/O error occurs
     * @throws RepositoryException if a repository error occurs
     */
    public int writeCnd(@NotNull Collection<String> nodeTypeNames, @NotNull Writer writer)
            throws IOException, RepositoryException {
        Collection<? extends QNodeTypeDefinition> nodeTypeDefinitions = resolveNodeTypesFromJcrNames(nodeTypeNames);
        CompactNodeTypeDefWriter cndWriter =
                new CompactNodeTypeDefWriter(writer, managerProvider.getNamespaceResolver(), true);
        Set<Name> written = new HashSet<>();
        int numWrittenNodeTypes = 0;
        for (QNodeTypeDefinition nodeTypeDefinition : nodeTypeDefinitions) {
            numWrittenNodeTypes += writeNodeType(
                    nodeTypeDefinition, cndWriter, written, managerProvider.getNodeTypeDefinitionProvider());
        }
        cndWriter.close();
        return numWrittenNodeTypes;
    }

    private int writeNodeType(
            Name nodeType,
            CompactNodeTypeDefWriter cndWriter,
            Set<Name> written,
            NodeTypeDefinitionProvider ntDefinitionProvider)
            throws IOException, RepositoryException {
        if (nodeType == null || written.contains(nodeType)) {
            return 0;
        }
        // exclude default node types
        if (managerProvider.isDefaultNodeType(managerProvider.getNameResolver().getJCRName(nodeType))) {
            return 0;
        }
        QNodeTypeDefinition ntDefinition = ntDefinitionProvider.getNodeTypeDefinition(nodeType);
        return writeNodeType(ntDefinition, cndWriter, written, ntDefinitionProvider);
    }

    private int writeNodeType(
            QNodeTypeDefinition ntDefinition,
            CompactNodeTypeDefWriter cndWriter,
            Set<Name> written,
            NodeTypeDefinitionProvider ntDefinitionProvider)
            throws IOException, RepositoryException {
        int numWrittenNodeTypes = 1;
        cndWriter.write(ntDefinition);
        written.add(ntDefinition.getName());
        // also write all referenced node types (except for those that are default node types)
        for (Name superType : ntDefinition.getSupertypes()) {
            numWrittenNodeTypes += writeNodeType(superType, cndWriter, written, ntDefinitionProvider);
        }
        for (QNodeDefinition cntDefinition : ntDefinition.getChildNodeDefs()) {
            writeNodeType(cntDefinition.getDefaultPrimaryType(), cndWriter, written, ntDefinitionProvider);
            if (cntDefinition.getRequiredPrimaryTypes() != null) {
                for (Name name : cntDefinition.getRequiredPrimaryTypes()) {
                    numWrittenNodeTypes += writeNodeType(name, cndWriter, written, ntDefinitionProvider);
                }
            }
        }
        return numWrittenNodeTypes;
    }
}
