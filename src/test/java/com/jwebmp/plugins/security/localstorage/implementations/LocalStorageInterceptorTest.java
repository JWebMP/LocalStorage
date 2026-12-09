package com.jwebmp.plugins.security.localstorage.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import com.jwebmp.core.base.ajax.AjaxCall;
import com.jwebmp.core.base.ajax.AjaxResponse;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;
import static org.junit.jupiter.api.Assertions.*;

class LocalStorageInterceptorTest {
    private static CallScopeProperties properties() {
        return IGuiceContext.get(CallScopeProperties.class);
    }

    @Test
    void aFirstVisitIsIssuedAFreshUuidThatTheBrowserIsToStoreAndTheCallCanSee() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            AjaxCall<?> call = new AjaxCall<>();
            AjaxResponse<?> response = new AjaxResponse<>();

            new LocalStorageInterceptor().intercept(call, response);

            String issued = response.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY);
            assertNotNull(issued, "the response must tell the browser which key to store");
            assertDoesNotThrow(() -> UUID.fromString(issued));
            assertEquals(issued, properties().getProperties().get(LOCAL_STORAGE_PARAMETER_KEY));
        });
    }

    @Test
    void everyFirstVisitGetsItsOwnKey() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            AjaxResponse<?> first = new AjaxResponse<>();
            AjaxResponse<?> second = new AjaxResponse<>();

            new LocalStorageInterceptor().intercept(new AjaxCall<>(), first);
            new LocalStorageInterceptor().intercept(new AjaxCall<>(), second);

            assertNotEquals(
                    first.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY),
                    second.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY));
        });
    }

    @Test
    void aReturningBrowserKeepsItsKeyAndIsNotReissuedOne() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            String known = UUID.randomUUID().toString();
            AjaxCall<?> call = new AjaxCall<>();
            call.getLocalStorage().put(LOCAL_STORAGE_PARAMETER_KEY, known);
            AjaxResponse<?> response = new AjaxResponse<>();

            new LocalStorageInterceptor().intercept(call, response);

            assertFalse(
                    response.getLocalStorage().containsKey(LOCAL_STORAGE_PARAMETER_KEY),
                    "a stored key must never be overwritten by the server");
            assertEquals(known, properties().getProperties().get(LOCAL_STORAGE_PARAMETER_KEY));
        });
    }

    @Test
    void unrelatedLocalStorageEntriesDoNotCountAsAnIdentity() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            AjaxCall<?> call = new AjaxCall<>();
            call.getLocalStorage().put("theme", "dark");
            AjaxResponse<?> response = new AjaxResponse<>();

            new LocalStorageInterceptor().intercept(call, response);

            assertNotNull(response.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY));
            assertFalse(response.getLocalStorage().containsKey("theme"), "other entries are left alone");
        });
    }
}
