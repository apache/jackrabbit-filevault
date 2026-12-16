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
import java.util.Set;

import org.apache.jackrabbit.commons.jackrabbit.authorization.AccessControlUtils;
import org.apache.jackrabbit.vault.fs.api.ImportInfo.Type;
import org.apache.jackrabbit.vault.fs.api.MultiPathMapping;
import org.apache.jackrabbit.vault.fs.api.PathMapping;
import org.apache.jackrabbit.vault.fs.api.WorkspaceFilter;
import org.apache.jackrabbit.vault.fs.config.ConfigurationException;
import org.apache.jackrabbit.vault.fs.config.DefaultWorkspaceFilter;
import org.apache.jackrabbit.vault.packaging.integration.IntegrationTestBase;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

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
        ImportInfoImpl importInfo = new ImportInfoImpl();

        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeExists("/tmp/foo/bar/tom");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.removeSubtree(admin.getNode("/tmp"), PathMapping.IDENTITY);
        admin.save();

        assertNodeMissing("/tmp");
        assertEquals(Set.of("/tmp"), importInfo.getModifications().keySet());
        assertEquals(Type.DEL, importInfo.getModifications().firstEntry().getValue());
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
        ImportInfoImpl importInfo = new ImportInfoImpl();

        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeExists("/tmp/foo/bar/tom");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.removeSubtree(admin.getNode("/tmp"), PathMapping.IDENTITY);
        admin.save();

        assertNodeExists("/tmp");
        assertNodeExists("/tmp/foo");
        assertNodeExists("/tmp/foo/bar");
        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeMissing("/tmp/foo/bar/tom");

        assertEquals(Set.of("/tmp/foo/bar/tom"), importInfo.getModifications().keySet());
        assertEquals(Type.DEL, importInfo.getModifications().firstEntry().getValue());
    }

    @Test
    public void testFullSubtreeRemovalWithRemappedPath()
            throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\"/>"
                + "</workspaceFilter>");
        ImportInfoImpl importInfo = new ImportInfoImpl();
        admin.move("/tmp", "/testroot");
        importInfo.onRemapped("/testroot", "/tmp");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        PathMapping pathMapping = new MultiPathMapping().link("/testroot", "/tmp");
        remover.removeSubtree(admin.getNode("/testroot"), pathMapping);
        admin.save();

        assertNodeMissing("/testroot");
        assertEquals(Set.of("/testroot"), importInfo.getModifications().keySet());
        assertEquals(Type.DEL, importInfo.getModifications().firstEntry().getValue());
    }

    @Test
    public void testExcludedParentKeepsChildNode() throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        createExcludedFileNodeWithMandatoryChild();

        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\">"
                + "    <exclude pattern=\"/tmp/excludedFile\"/>"
                + "  </filter>"
                + "</workspaceFilter>");
        ImportInfoImpl importInfo = new ImportInfoImpl();

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.removeSubtree(admin.getNode("/tmp"), PathMapping.IDENTITY);
        admin.save();

        assertNodeExists("/tmp");
        assertNodeExists("/tmp/excludedFile");
        assertNodeExists("/tmp/excludedFile/jcr:content");
        assertNodeMissing("/tmp/foo");

        assertEquals(
                Set.of("/tmp/foo", "/tmp/foo/bar", "/tmp/foo/bar/tobi", "/tmp/foo/bar/tom"),
                importInfo.getModifications().keySet());
        assertEquals(Type.DEL, importInfo.getModifications().get("/tmp/foo"));
        assertEquals(Type.DEL, importInfo.getModifications().get("/tmp/foo/bar"));
        assertEquals(Type.DEL, importInfo.getModifications().get("/tmp/foo/bar/tobi"));
        assertEquals(Type.DEL, importInfo.getModifications().get("/tmp/foo/bar/tom"));
    }

    @Test
    public void testRemoveMandatoryChildNodeFirst() throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        createExcludedFileNodeWithMandatoryChild();

        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\">"
                + "    <exclude pattern=\"/tmp/unused\"/>"
                + "  </filter>"
                + "</workspaceFilter>");
        ImportInfoImpl importInfo = new ImportInfoImpl();

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.removeSubtree(admin.getNode("/tmp"), PathMapping.IDENTITY);
        admin.save();

        assertNodeMissing("/tmp");
    }

    @Test
    public void testProtectedNodeRemoval() throws IOException, RepositoryException, ConfigurationException {
        createTmpSubtree();
        WorkspaceFilter filter = loadFilter("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<workspaceFilter version=\"1.0\">"
                + "  <filter root=\"/tmp\">"
                + "    <exclude pattern=\"/tmp/excludedFile\"/>"
                + "  </filter>"
                + "</workspaceFilter>");
        ImportInfoImpl importInfo = new ImportInfoImpl();

        createAclProtectedNode(admin.getNode("/tmp/foo/bar"));
        assertNodeExists("/tmp/foo/bar/tobi");
        assertNodeExists("/tmp/foo/bar/tom");

        WorkspaceFilterAwareSubtreeRemover remover = new WorkspaceFilterAwareSubtreeRemover(importInfo, filter);
        remover.removeSubtree(admin.getNode("/tmp"), PathMapping.IDENTITY);
        admin.save();

        assertNodeMissing("/tmp");
        assertEquals(Type.DEL, importInfo.getModifications().firstEntry().getValue());
    }

    private void createTmpSubtree() throws RepositoryException {
        Node tmp = admin.getRootNode().addNode("tmp", "nt:folder");
        Node foo = tmp.addNode("foo", "nt:folder");
        Node bar = foo.addNode("bar", "nt:folder");
        bar.addNode("tobi", "nt:folder");
        bar.addNode("tom", "nt:folder");
        admin.save();
    }

    private void createExcludedFileNodeWithMandatoryChild() throws RepositoryException {
        Node file = admin.getNode("/tmp").addNode("excludedFile", "nt:file");
        Node content = file.addNode("jcr:content", "nt:resource");
        content.setProperty("jcr:mimeType", "text/plain");
        content.setProperty("jcr:lastModified", System.currentTimeMillis());
        content.setProperty("jcr:data", "x");
        admin.save();
    }

    private void createAclProtectedNode(Node node) throws RepositoryException {
        AccessControlUtils.denyAllToEveryone(admin, node.getPath());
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
