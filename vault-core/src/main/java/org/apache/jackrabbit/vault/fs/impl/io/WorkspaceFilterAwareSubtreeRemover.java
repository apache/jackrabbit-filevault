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
import javax.jcr.RepositoryException;

import org.apache.jackrabbit.vault.fs.api.ImportInfo;
import org.apache.jackrabbit.vault.fs.api.PathMapping;
import org.apache.jackrabbit.vault.fs.api.WorkspaceFilter;
import org.apache.jackrabbit.vault.util.UncheckedRepositoryException;

/**
 * Helper class to remove a subtree of nodes while respecting the workspace filter.
 * This ensures that nodes having a path excluded by the filter rule are not removed, and neither are their ancestors.
 */
public class WorkspaceFilterAwareSubtreeRemover {

    private final ImportInfo importInfo;
    private final WorkspaceFilter filter;

    public WorkspaceFilterAwareSubtreeRemover(ImportInfoImpl importInfo, WorkspaceFilter filter) {
        this.importInfo = importInfo;
        this.filter = filter;
    }

    /**
     * Removes the given node and its subtree, while respecting the workspace filter.
     * If a node is fully covered by the filter, it will be removed directly. Otherwise, only the children that are
     * covered by the filter will be removed.
     * Non-empty (i.e. non-leaf) nodes are always kept.
     *
     * @param node the node to remove
     * @
     * @throws RepositoryException if an error occurs while removing nodes
     */
    void remove(Node node, PathMapping pathMapping) throws RepositoryException {
        // if the node is fully covered, then we can remove it directly, otherwise we need to traverse the subtree and
        // remove only the children that are covered by the filter
        String path = pathMapping.map(node.getPath());
        if (filter.containsFullSubtree(path)) {
            removeAndNotify(node);
            return;
        }
        WorkspaceFilterAwareNodeVisitor visitor = new WorkspaceFilterAwareNodeVisitor(filter, pathMapping, n -> {
            try {
                // only if node has no children left, we can safely remove it
                if (n.hasNodes()) {
                    return;
                }
                removeAndNotify(n);
            } catch (RepositoryException e) {
                throw new UncheckedRepositoryException(e);
            }
        });
        try {
            visitor.visit(node);
        } catch (UncheckedRepositoryException e) {
            throw e.getCause();
        }
    }

    private void removeAndNotify(Node node) throws RepositoryException {
        String path = node.getPath();
        node.remove();
        importInfo.onDeleted(path);
    }
}
