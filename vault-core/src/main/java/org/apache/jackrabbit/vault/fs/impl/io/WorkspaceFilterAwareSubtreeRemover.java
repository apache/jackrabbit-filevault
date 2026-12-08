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

import java.util.Collection;
import java.util.HashSet;

import org.apache.jackrabbit.commons.JcrUtils;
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
     * Protected nodes are removed along with their parent node, and are not removed directly.
     * The changes are not persisted to the repository, and the caller is responsible for saving the session after the removal.
     *
     * @param node the node to remove
     * @param pathMapping the path mapping to use for mapping node paths before checking against the filter, the src path is the new path and the target path is the original path, this is necessary to ensure that the filter is applied to the correct paths when removing nodes
     * @throws RepositoryException if an error occurs while removing nodes
     */
    void removeSubtree(Node node, PathMapping pathMapping) throws RepositoryException {
        // if the node is fully covered, then we can remove it directly, otherwise we need to traverse the subtree and
        // remove only the children that are covered by the filter
        String path = pathMapping.map(node.getPath());
        if (filter.containsCompleteSubtree(path)) {
            removeAndNotify(node, true);
            return;
        }
        Collection<String> pathsOfNodesToRemoveWithParent = new HashSet<>();
        WorkspaceFilterAwareNodeVisitor visitor = new WorkspaceFilterAwareNodeVisitor(
                filter, pathMapping, (n, depth) -> checkAndRemove(n, depth, pathsOfNodesToRemoveWithParent));
        try {
            visitor.visit(node);
        } catch (UncheckedRepositoryException e) {
            throw e.getCause();
        }
    }

    private void checkAndRemove(Node node, Integer depth, Collection<String> pathsOfNodesToRemoveWithParent) {
        try {
            // only if node has no children or only children supposed to be removed with parent (protected nodes) we can
            // remove it, otherwise we need to keep it
            if (node.hasNodes()) {
                for (Node child : JcrUtils.getChildNodes(node)) {
                    if (!pathsOfNodesToRemoveWithParent.contains(child.getPath())) {
                        return;
                    }
                }
            }
            if (!removeAndNotify(node, depth == 0)) {
                pathsOfNodesToRemoveWithParent.add(node.getPath());
            }
        } catch (RepositoryException e) {
            throw new UncheckedRepositoryException(e);
        }
    }

    /**
     * Removes the given node and notifies the import info about the deletion.
     * @param node
     * @param isRoot
     * @return true if the node was removed, false if it was not removed because it is protected and not the root node (needs to be removed along with its parent)
     * @throws RepositoryException
     */
    private boolean removeAndNotify(Node node, boolean isRoot) throws RepositoryException {
        String path = node.getPath();
        // try to delete protected nodes along with their parent node, otherwise we will get a
        // ConstraintViolationException
        if (node.getDefinition().isProtected() && !isRoot) {
            // remove along with the parent node
            return false;
        }
        // removing a mandatory child node first is no problem in either Oak or Jackrabbit as long as the parent node is
        // removed in the same session
        node.remove();
        importInfo.onDeleted(path);
        return true;
    }
}
