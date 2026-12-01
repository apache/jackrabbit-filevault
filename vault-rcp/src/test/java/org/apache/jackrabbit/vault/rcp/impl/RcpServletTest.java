/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.jackrabbit.vault.rcp.impl;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.Collections;

import javax.jcr.Repository;
import javax.jcr.RepositoryException;
import javax.jcr.Session;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;

import org.apache.jackrabbit.api.JackrabbitSession;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.request.RequestPathInfo;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.commons.json.JSONObject;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

/**
 * Tests for {@link RcpServlet}.
 */
public class RcpServletTest {

    private RcpServlet servlet;
    private SlingHttpServletRequest request;
    private SlingHttpServletResponse response;
    private ResourceResolver resolver;
    private Session session;
    private RcpTaskManager taskManager;
    private StringWriter output;

    @Before
    public void setUp() throws Exception {
        servlet = new RcpServlet();
        request = Mockito.mock(SlingHttpServletRequest.class);
        response = Mockito.mock(SlingHttpServletResponse.class);
        resolver = Mockito.mock(ResourceResolver.class);
        session = Mockito.mock(Session.class);
        taskManager = Mockito.mock(RcpTaskManager.class);
        output = new StringWriter();
        Mockito.when(request.getResourceResolver()).thenReturn(resolver);
        Mockito.when(resolver.adaptTo(Session.class)).thenReturn(session);
        Mockito.when(session.getUserID()).thenReturn("regular-user");
        Mockito.when(response.getWriter()).thenReturn(new PrintWriter(output));
        Field taskManagerField = RcpServlet.class.getDeclaredField("taskMgr");
        taskManagerField.setAccessible(true);
        taskManagerField.set(servlet, taskManager);
    }

    @Test
    public void rejectsUnauthorizedGetBeforeReadingTasks() throws Exception {
        servlet.doGet(request, response);
        verifyForbidden();
        Mockito.verify(request, Mockito.never()).getRequestPathInfo();
    }

    @Test
    public void rejectsUnauthorizedPostBeforeReadingCommands() throws Exception {
        servlet.doPost(request, response);
        verifyForbidden();
        Mockito.verify(request, Mockito.never()).getReader();
    }

    @Test
    public void rejectsGetAndPostWithoutSession() throws Exception {
        Mockito.when(resolver.adaptTo(Session.class)).thenReturn(null);
        servlet.doGet(request, response);
        servlet.doPost(request, response);
        Mockito.verify(response, Mockito.times(2)).sendError(Mockito.eq(HttpServletResponse.SC_FORBIDDEN),
                Mockito.anyString());
        Mockito.verifyZeroInteractions(taskManager);
        Mockito.verify(request, Mockito.never()).getReader();
    }

    @Test
    public void allowsBuiltInAdministratorsToReadTasks() throws Exception {
        for (String userId : new String[] {"admin", "system", "administrators"}) {
            Mockito.when(session.getUserID()).thenReturn(userId);
            Mockito.when(request.getRequestPathInfo()).thenReturn(Mockito.mock(RequestPathInfo.class));
            Mockito.when(taskManager.getTasks()).thenReturn(Collections.<String, RcpTask>emptyMap());
            servlet.doGet(request, response);
        }
        Mockito.verify(taskManager, Mockito.times(3)).getTasks();
        Mockito.verify(response, Mockito.never()).sendError(Mockito.anyInt(), Mockito.anyString());
    }

    @Test
    public void allowsConfiguredIdentityToReadTasks() throws Exception {
        RcpServlet.Config config = Mockito.mock(RcpServlet.Config.class);
        Mockito.when(config.allowedAuthIdsOrPrincipalNames()).thenReturn(new String[] {"regular-user"});
        servlet.activate(config);
        Mockito.when(request.getRequestPathInfo()).thenReturn(Mockito.mock(RequestPathInfo.class));
        Mockito.when(taskManager.getTasks()).thenReturn(Collections.<String, RcpTask>emptyMap());
        servlet.doGet(request, response);
        Assert.assertEquals(0, new JSONObject(output.toString()).getJSONArray("tasks").length());
    }

    @Test
    public void nullConfigurationDoesNotGrantAdditionalAccess() throws Exception {
        servlet.activate(Mockito.mock(RcpServlet.Config.class));
        servlet.doGet(request, response);
        verifyForbidden();
    }

    @Test
    public void allowsAdministratorToExecutePostCommand() throws Exception {
        Mockito.when(session.getUserID()).thenReturn("admin");
        Mockito.when(request.getReader()).thenReturn(
                new BufferedReader(new StringReader("{\"cmd\":\"stop\",\"id\":\"task\"}")));
        RcpTask task = new RcpTask(null, null, null, "/destination", "task");
        Mockito.when(taskManager.getTasks()).thenReturn(Collections.singletonMap("task", task));
        servlet.doPost(request, response);
        JSONObject result = new JSONObject(output.toString());
        Assert.assertEquals("ok", result.getString("status"));
        Assert.assertEquals("task", result.getString("id"));
        Mockito.verify(response, Mockito.never()).sendError(Mockito.anyInt(), Mockito.anyString());
    }

    @Test
    public void repositoryFailurePreventsGetAndPostProcessing() throws Exception {
        JackrabbitSession failingSession = Mockito.mock(JackrabbitSession.class);
        Mockito.when(resolver.adaptTo(Session.class)).thenReturn(failingSession);
        Mockito.when(failingSession.getRepository()).thenReturn(Mockito.mock(Repository.class));
        Mockito.when(failingSession.getUserID()).thenReturn("regular-user");
        RepositoryException failure = new RepositoryException("Permissions unavailable");
        Mockito.when(failingSession.getUserManager()).thenThrow(failure);
        try {
            servlet.doGet(request, response);
            Assert.fail("GET must propagate the permission evaluation failure");
        } catch (ServletException e) {
            Assert.assertSame(failure, e.getCause());
        }
        try {
            servlet.doPost(request, response);
            Assert.fail("POST must propagate the permission evaluation failure");
        } catch (ServletException e) {
            Assert.assertSame(failure, e.getCause());
        }
        Mockito.verifyZeroInteractions(taskManager);
        Mockito.verify(request, Mockito.never()).getReader();
    }

    private void verifyForbidden() throws Exception {
        Mockito.verify(response).sendError(Mockito.eq(HttpServletResponse.SC_FORBIDDEN), Mockito.anyString());
        Mockito.verifyZeroInteractions(taskManager);
        Assert.assertEquals("", output.toString());
    }
}
