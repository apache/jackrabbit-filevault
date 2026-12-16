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
package org.apache.jackrabbit.vault.fs.api;

import org.apache.jackrabbit.vault.fs.config.ConfigurationException;
import org.apache.jackrabbit.vault.fs.filter.DefaultPathFilter;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PathFilterSetTest {

    @Test
    public void testContainsCompleteSubtreeEmptyEntries() {
        PathFilterSet set = new PathFilterSet("/content");

        assertTrue(set.containsCompleteSubtree("/content/site"));
        assertFalse(set.containsCompleteSubtree("/apps"));
    }

    @Test
    public void testContainsCompleteSubtreeWithFirstExclude() throws ConfigurationException {
        PathFilterSet set = new PathFilterSet("/content");
        set.addExclude(new DefaultPathFilter(".*\\.gif"));

        assertFalse(set.containsCompleteSubtree("/content/site"));
    }

    @Test
    public void testContainsCompleteSubtreeWithFirstInclude() throws ConfigurationException {
        PathFilterSet set = new PathFilterSet("/content");
        // implicit exclude for all other descendants of /content, so full subtree inclusion is not guaranteed
        set.addInclude(new DefaultPathFilter(".*\\.gif"));

        assertFalse(set.containsCompleteSubtree("/content"));
    }

    @Test
    public void testContainsCompleteSubtreeIncludeAllButLaterExclude() throws ConfigurationException {
        PathFilterSet set = new PathFilterSet("/content");
        set.addInclude(new DefaultPathFilter("/content/public(/.*)?"));
        set.addExclude(new DefaultPathFilter("/content/private(/.*)?"));

        assertFalse(set.containsCompleteSubtree("/content"));
    }
}
