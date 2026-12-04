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

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;

public class StandaloneCndWriterTest {

    private static final String TEST_NAMESPACE_URI = "https://jackrabbit.apache.org/filevault/test";
    private static final String TEST_CND =
            "<fv='" + TEST_NAMESPACE_URI + "'>\n" + "[fv:base] > nt:base\n" + "[fv:child] > fv:base\n";

    @Test
    public void testWriteCndSupportsQualifiedAndExpandedNodeTypeNames() throws Exception {
        StandaloneCndWriter qualifiedWriter = new StandaloneCndWriter();
        qualifiedWriter.registerNodeTypes(new StringReader(TEST_CND));
        StringWriter qualifiedOutput = new StringWriter();
        int numQualifiedTypes = qualifiedWriter.writeCnd(Arrays.asList("fv:child"), qualifiedOutput);

        StandaloneCndWriter expandedWriter = new StandaloneCndWriter();
        expandedWriter.registerNodeTypes(new StringReader(TEST_CND));
        StringWriter expandedOutput = new StringWriter();
        int numExpandedTypes = expandedWriter.writeCnd(
                Arrays.asList(NameUtil.getExpandedNameString(TEST_NAMESPACE_URI, "child")), expandedOutput);

        Assert.assertTrue(numQualifiedTypes > 0);
        Assert.assertEquals(numQualifiedTypes, numExpandedTypes);
        Assert.assertEquals(qualifiedOutput.toString(), expandedOutput.toString());
        Assert.assertTrue(qualifiedOutput.toString().contains("[fv:child]"));
        Assert.assertTrue(qualifiedOutput.toString().contains("[fv:base]"));
        // must not contain the default node types
        Assert.assertFalse(qualifiedOutput.toString().contains("[nt:base]"));
    }
}
