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
package org.apache.jackrabbit.vault.packaging.impl;

import java.security.Principal;
import java.util.Arrays;
import java.util.Collections;

import javax.jcr.Repository;
import javax.jcr.RepositoryException;
import javax.jcr.Session;

import org.apache.jackrabbit.api.JackrabbitSession;
import org.apache.jackrabbit.api.security.user.Authorizable;
import org.apache.jackrabbit.api.security.user.Group;
import org.apache.jackrabbit.api.security.user.UserManager;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

/**
 * Tests for {@link AdminPermissionChecker}.
 */
public class AdminPermissionCheckerAuthorizationTest {

    private JackrabbitSession session;
    private Repository repository;
    private UserManager userManager;

    @Before
    public void setUp() throws RepositoryException {
        session = Mockito.mock(JackrabbitSession.class);
        repository = Mockito.mock(Repository.class);
        userManager = Mockito.mock(UserManager.class);
        Mockito.when(session.getRepository()).thenReturn(repository);
        Mockito.when(session.getUserManager()).thenReturn(userManager);
        Mockito.when(session.getUserID()).thenReturn("regular-user");
    }

    @Test
    public void allowsBuiltInAndConfiguredUserIds() throws RepositoryException {
        for (String userId : Arrays.asList("admin", "system", "administrators", "rcp-operator")) {
            Mockito.when(session.getUserID()).thenReturn(userId);
            Assert.assertTrue(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operator"));
        }
    }

    @Test
    public void preservesSingleArgumentAuthorization() throws RepositoryException {
        Mockito.when(session.getUserID()).thenReturn("admin");
        Assert.assertTrue(AdminPermissionChecker.hasAdministrativePermissions(session));
    }

    @Test
    public void deniesMissingAuthorizableAndNullAdditionalIds() throws RepositoryException {
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, (String[]) null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNullSession() throws RepositoryException {
        AdminPermissionChecker.hasAdministrativePermissions(null, "rcp-operator");
    }

    @Test
    public void checksPlainJcrSessionUserIds() throws RepositoryException {
        Session plainSession = Mockito.mock(Session.class);
        Mockito.when(plainSession.getUserID()).thenReturn("regular-user");
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(plainSession));
        Assert.assertTrue(AdminPermissionChecker.hasAdministrativePermissions(plainSession, "regular-user"));
    }

    @Test
    public void allowsConfiguredAndBuiltInGroups() throws RepositoryException {
        Authorizable user = Mockito.mock(Authorizable.class);
        Group otherGroup = Mockito.mock(Group.class);
        Group adminGroup = Mockito.mock(Group.class);
        Mockito.when(userManager.getAuthorizable("regular-user")).thenReturn(user);
        Mockito.when(otherGroup.getID()).thenReturn("other-group");
        for (String groupId : Arrays.asList("administrators", "rcp-operators")) {
            Mockito.when(adminGroup.getID()).thenReturn(groupId);
            Mockito.when(user.memberOf()).thenReturn(Arrays.asList(otherGroup, adminGroup).iterator());
            Assert.assertTrue(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
        }
        Mockito.when(user.memberOf()).thenReturn(Collections.singletonList(otherGroup).iterator());
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
        Mockito.when(user.memberOf()).thenReturn(Collections.<Group>emptyList().iterator());
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session));
    }

    @Test
    public void allowsConfiguredBoundPrincipalOnSupportedOak() throws RepositoryException {
        Mockito.when(repository.getDescriptor(Repository.REP_NAME_DESC)).thenReturn("Apache Jackrabbit Oak");
        Mockito.when(repository.getDescriptor(Repository.REP_VERSION_DESC)).thenReturn("1.40-SNAPSHOT");
        Principal principal = Mockito.mock(Principal.class);
        Mockito.when(principal.getName()).thenReturn("rcp-operators");
        Mockito.when(session.getAttribute("oak.bound-principals")).thenReturn(Collections.singleton(principal));
        Assert.assertTrue(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, "other-principal"));
        Mockito.when(session.getAttribute("oak.bound-principals")).thenReturn(null);
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
        Mockito.when(session.getAttribute("oak.bound-principals")).thenReturn(Collections.emptySet());
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
    }

    @Test
    public void ignoresBoundPrincipalsOnUnsupportedRepositories() throws RepositoryException {
        Mockito.when(repository.getDescriptor(Repository.REP_NAME_DESC)).thenReturn("Apache Jackrabbit Oak");
        Mockito.when(repository.getDescriptor(Repository.REP_VERSION_DESC)).thenReturn("1.39.0");
        Assert.assertFalse(AdminPermissionChecker.hasAdministrativePermissions(session, "rcp-operators"));
        Mockito.verify(session, Mockito.never()).getAttribute("oak.bound-principals");
    }

    @Test
    public void recognizesSupportedOakVersions() {
        Mockito.when(repository.getDescriptor(Repository.REP_NAME_DESC)).thenReturn("Apache Jackrabbit Oak");
        for (String version : Arrays.asList("1.40", "1.40.2", "1.40-SNAPSHOT", "1.80.0", "2.0.0")) {
            Mockito.when(repository.getDescriptor(Repository.REP_VERSION_DESC)).thenReturn(version);
            Assert.assertTrue(version, AdminPermissionChecker.isOakVersionExposingBoundPrincipals(repository));
        }
        for (String version : Arrays.asList("0.99.0", "1.39.9", "1.4", "invalid", "1", ".40", "1.",
                "1.x", "x.40", "999999999999.40", "1.999999999999")) {
            Mockito.when(repository.getDescriptor(Repository.REP_VERSION_DESC)).thenReturn(version);
            Assert.assertFalse(version, AdminPermissionChecker.isOakVersionExposingBoundPrincipals(repository));
        }
        Mockito.when(repository.getDescriptor(Repository.REP_VERSION_DESC)).thenReturn(null);
        Assert.assertFalse(AdminPermissionChecker.isOakVersionExposingBoundPrincipals(repository));
        Mockito.when(repository.getDescriptor(Repository.REP_NAME_DESC)).thenReturn("Apache Jackrabbit");
        Assert.assertFalse(AdminPermissionChecker.isOakVersionExposingBoundPrincipals(repository));
    }

    @Test(expected = RepositoryException.class)
    public void propagatesRepositoryFailure() throws RepositoryException {
        Mockito.when(userManager.getAuthorizable("regular-user")).thenThrow(new RepositoryException("Unavailable"));
        AdminPermissionChecker.hasAdministrativePermissions(session);
    }
}
