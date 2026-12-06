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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.jackrabbit.vault.fs.api.ImportInfo;
import org.apache.jackrabbit.vault.fs.api.WorkspaceFilter;
import org.apache.jackrabbit.vault.fs.config.ConfigurationException;
import org.apache.jackrabbit.vault.fs.config.DefaultWorkspaceFilter;
import org.apache.jackrabbit.vault.packaging.integration.IntegrationTestBase;
import org.junit.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Integration tests for subtree removals with and without full filter coverage.
 */
public class WorkspaceFilterAwareSubtreeRemoverIT extends IntegrationTestBase {

    @Test
    public void testFullSubtreeRemoval() throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\"/>"
                + "</workspaceFilter>");
        ImportInfo importInfo = mock(ImportInfo.class);

        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeExists("/tmp/foo/bar/tom");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.remove(admin.getNode("/tmp"));
        admin.save();

        assertNodeMissing("/tmp");
        verify(importInfo).onDeleted("/tmp");
        verifyNoMoreInteractions(importInfo);
    }

    @Test
    public void testPartialSubtreeRemovalKeepsExcludedDescendant()
            throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\">"
                + "    <exclude pattern=\"/tmp/foo/bar/tobi(/.*)?\"/>"
                + "  </filter>"
                + "</workspaceFilter>");
        ImportInfo importInfo = mock(ImportInfo.class);

        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeExists("/tmp/foo/bar/tom");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.remove(admin.getNode("/tmp"));
        admin.save();

        assertNodeExists("/tmp");
        assertNodeExists("/tmp/foo");
        assertNodeExists("/tmp/foo/bar");
        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeMissing("/tmp/foo/bar/tom");
        verify(importInfo).onDeleted("/tmp/foo/bar/tom");
        verifyNoMoreInteractions(importInfo);
    }

    private void createTmpSubtree() throws RepositoryException {
        Node tmp = admin.getRootNode().addNode("tmp", "nt:folder");
        Node foo = tmp.addNode("foo", "nt:folder");
        Node bar = foo.addNode("bar", "nt:folder");
        bar.addNode("tobi", "nt:folder");
        bar.addNode("tom", "nt:folder");
        admin.save();
    }

    private WorkspaceFilter loadFilter(String filterXml) throws IOException, ConfigurationException {
        DefaultWorkspaceFilter filter = new DefaultWorkspaceFilter();
        try (ByteArrayInputStream stream = new ByteArrayInputStream(filterXml.getBytes(StandardCharsets.UTF_8))) {
            filter.load(stream);
        }
        return filter;
    }
}
