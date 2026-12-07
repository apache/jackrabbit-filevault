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
package org.apache.jackrabbit.vault.fs.impl.io;

import javax.jcr.Node;
import javax.jcr.Property;
import javax.jcr.RepositoryException;

import java.util.function.BiConsumer;

import org.apache.jackrabbit.commons.predicate.Predicate;
import org.apache.jackrabbit.commons.visitor.FilteringItemVisitor;
import org.apache.jackrabbit.vault.fs.api.PathMapping;
import org.apache.jackrabbit.vault.fs.api.WorkspaceFilter;
import org.apache.jackrabbit.vault.util.UncheckedRepositoryException;

/**
 * A breadth-first post-order visitor of nodes below a given root node.
 * The traversal only visits nodes that are included by the filter, and skips nodes that are excluded by the filter (including their subtrees).
 * Calls a given consumer for each visited node after all of its children have been visited (post-order).
 * This is particularly handy when removing subtrees, as it ensures that child nodes are removed before their parents.
 */
public class WorkspaceFilterAwareNodeVisitor extends FilteringItemVisitor {

    private final WorkspaceFilter filter;
    private final BiConsumer<Node, Integer> nodeConsumer;
    private final PathMapping pathMapping;

    /**
     * Creates a new visitor that will traverse the subtree below the given root node and call the given consumer for each node that is included by the given workspace filter.
     * @param filter the workspace filter to use for determining whether a node is included or not
     * @param pathMapping the path mapping to use for mapping node paths before checking against the filter, the src path is the new path and the target path is the original path, this is necessary to ensure that the filter is applied to the correct paths when removing nodes
     * @param nodeConsumer the consumer to call for each included node, the first argument is the node, the second argument is the depth of the node in the subtree (0 for the root node, 1 for its children, etc.)
     */
    WorkspaceFilterAwareNodeVisitor(
            WorkspaceFilter filter, PathMapping pathMapping, BiConsumer<Node, Integer> nodeConsumer) {
        this.filter = filter;
        this.pathMapping = pathMapping;
        this.nodeConsumer = nodeConsumer;
        this.setTraversalPredicate(new WorkspaceFilterIncludePredicate());
    }

    @Override
    protected void entering(Node node, int level) throws RepositoryException {
        // nothing to do here, we only care about the leaving event
    }

    @Override
    protected void leaving(Node node, int level) throws RepositoryException {
        nodeConsumer.accept(node, level);
    }

    @Override
    protected void entering(Property property, int level) throws RepositoryException {
        // we don't care about properties, so we don't need to do anything here
    }

    @Override
    protected void leaving(Property property, int level) throws RepositoryException {
        // we don't care about properties, so we don't need to do anything here
    }

    private final class WorkspaceFilterIncludePredicate implements Predicate {

        @Override
        public boolean evaluate(Object object) {
            if (object instanceof Node) {
                Node node = (Node) object;
                try {
                    String path = pathMapping.map(node.getPath());
                    if (filter.contains(path)) {
                        return true;
                    }
                } catch (RepositoryException e) {
                    throw new UncheckedRepositoryException(e);
                }
            }
            return false;
        }
    }
}
