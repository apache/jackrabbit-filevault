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

import java.util.function.Consumer;

import org.apache.jackrabbit.commons.predicate.Predicate;
import org.apache.jackrabbit.commons.visitor.FilteringItemVisitor;
import org.apache.jackrabbit.vault.fs.api.WorkspaceFilter;
import org.apache.jackrabbit.vault.util.UncheckedRepositoryException;

/**
 * A breadth-first post-order visitor of nodes below a given root node.
 * This is particularly handy when removing subtrees, as it ensures that child nodes are removed before their parents.
 */
public class WorkspaceFilterAwareNodeVisitor extends FilteringItemVisitor {

    private final WorkspaceFilter filter;
    private final Consumer<Node> nodeConsumer;

    WorkspaceFilterAwareNodeVisitor(WorkspaceFilter filter, Consumer<Node> nodeConsumer) {
        this.filter = filter;
        this.setIncludePredicate(new WorkspaceFilterIncludePredicate());
        this.nodeConsumer = nodeConsumer;
    }

    @Override
    protected void entering(Node node, int level) throws RepositoryException {
        // nothing to do here, we only care about the leaving event
    }

    @Override
    protected void leaving(Node node, int level) throws RepositoryException {
        // only if node has no children left, we can safely remove it, so we only care about the leaving event
        nodeConsumer.accept(node);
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
                    if (filter.contains(node.getPath())) {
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
