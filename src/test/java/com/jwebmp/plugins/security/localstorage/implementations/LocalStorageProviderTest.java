package com.jwebmp.plugins.security.localstorage.implementations;

import com.google.inject.Key;
import com.google.inject.ProvisionException;
import com.google.inject.name.Names;
import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import com.guicedee.client.scopes.CallScopeSource;
import com.jwebmp.core.base.ajax.AjaxCall;
import com.jwebmp.core.base.ajax.AjaxResponse;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;
import static org.junit.jupiter.api.Assertions.*;

/** Resolves the {@code @Named("localstorage")} bindings the way application code injects them. */
class LocalStorageProviderTest {
    private static final Key<String> STRING_KEY = Key.get(String.class, Names.named("localstorage"));
    private static final Key<UUID> UUID_KEY = Key.get(UUID.class, Names.named("localstorage"));

    @Test
    void aCallWithoutAnyLocalStorageHasNoIdentityYet() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            assertNull(IGuiceContext.get(STRING_KEY));
            assertNull(IGuiceContext.get(UUID_KEY));
        });
    }

    @Test
    void theStoredKeyIsInjectedAsTheStringAndAsAParsedUuid() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            UUID known = UUID.randomUUID();
            IGuiceContext.get(AjaxCall.class).getLocalStorage().put(LOCAL_STORAGE_PARAMETER_KEY, known.toString());

            assertEquals(known.toString(), IGuiceContext.get(STRING_KEY));
            assertEquals(known, IGuiceContext.get(UUID_KEY));
        });
    }

    @Test
    void aCallWithOtherEntriesButNoKeyIsGivenOneThatIsEchoedBackToTheBrowser() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            AjaxCall<?> call = IGuiceContext.get(AjaxCall.class);
            AjaxResponse<?> response = IGuiceContext.get(AjaxResponse.class);
            call.getLocalStorage().put("theme", "dark");

            String generated = IGuiceContext.get(STRING_KEY);

            assertDoesNotThrow(() -> UUID.fromString(generated));
            assertEquals(generated, call.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY));
            assertEquals(generated, response.getLocalStorage().get(LOCAL_STORAGE_PARAMETER_KEY));
            assertEquals(UUID.fromString(generated), IGuiceContext.get(UUID_KEY), "both bindings agree on one identity");
        });
    }

    @Test
    void aWebSocketCallUsesTheKeyItsSocketRegisteredInsteadOfMintingANewOne() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            String registered = UUID.randomUUID().toString();
            CallScopeProperties properties = IGuiceContext.get(CallScopeProperties.class);
            properties.setSource(CallScopeSource.WebSocket);
            properties.getProperties().put(LOCAL_STORAGE_PARAMETER_KEY, registered);
            IGuiceContext.get(AjaxCall.class).getLocalStorage().put("theme", "dark");

            assertEquals(registered, IGuiceContext.get(STRING_KEY));
            assertFalse(IGuiceContext.get(AjaxResponse.class).getLocalStorage().containsKey(LOCAL_STORAGE_PARAMETER_KEY));
        });
    }

    @Test
    void aTamperedKeyThatIsNotAUuidIsRejectedForTheUuidBinding() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            IGuiceContext.get(AjaxCall.class).getLocalStorage().put(LOCAL_STORAGE_PARAMETER_KEY, "not-a-uuid");

            ProvisionException failure = assertThrows(ProvisionException.class, () -> IGuiceContext.get(UUID_KEY));
            assertInstanceOf(IllegalArgumentException.class, failure.getCause());
        });
    }
}
