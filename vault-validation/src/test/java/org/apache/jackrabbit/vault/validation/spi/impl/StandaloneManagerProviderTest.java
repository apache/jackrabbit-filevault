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
package org.apache.jackrabbit.vault.validation.spi.impl;

import javax.jcr.NamespaceRegistry;

import org.apache.jackrabbit.vault.validation.spi.util.NameUtil;
import org.junit.Assert;
import org.junit.Test;

public class StandaloneManagerProviderTest {

    @Test
    public void testIsDefaultNodeTypeForQualifiedAndExpandedName() throws Exception {
        StandaloneManagerProvider managerProvider = new StandaloneManagerProvider();

        String qualifiedName = "nt:folder";
        String expandedName = toExpandedNameForNtNamespace("folder");

        Assert.assertTrue(managerProvider.isDefaultNodeType(qualifiedName));
        Assert.assertTrue(managerProvider.isDefaultNodeType(expandedName));

        Assert.assertFalse(managerProvider.isDefaultNodeType("nt:notExisting"));
        Assert.assertFalse(managerProvider.isDefaultNodeType(toExpandedNameForNtNamespace("notExisting")));
    }

    @Test
    public void testIsDefaultNodeTypeWithoutDefaultRegistration() throws Exception {
        StandaloneManagerProvider managerProvider = new StandaloneManagerProvider(false);

        Assert.assertFalse(managerProvider.isDefaultNodeType("nt:folder"));
        Assert.assertFalse(managerProvider.isDefaultNodeType(toExpandedNameForNtNamespace("folder")));
    }

    private static String toExpandedNameForNtNamespace(String localName) {
        return NameUtil.getExpandedNameString(NamespaceRegistry.NAMESPACE_NT, localName);
    }
}
