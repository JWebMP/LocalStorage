package com.jwebmp.plugins.security.localstorage.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import com.guicedee.client.services.websocket.WebSocketMessageReceiver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;
import static org.junit.jupiter.api.Assertions.*;

class LocalStorageWSMessageReceiverTest {
    @AfterEach
    void restoreDefaults() {
        LocalStorageWSMessageReceiver.setEnabled(true);
    }

    private static WebSocketMessageReceiver<?> message(Object localStorage) {
        Map<String, Object> data = new HashMap<>();
        if (localStorage != null) {
            data.put("localStorage", localStorage);
        }
        return new WebSocketMessageReceiver<>("LocalStorage", data);
    }

    private static void receive(WebSocketMessageReceiver<?> message) {
        new LocalStorageWSMessageReceiver().receiveMessage(message).await().indefinitely();
    }

    private static Object registeredKey() {
        return IGuiceContext.get(CallScopeProperties.class).getProperties().get(LOCAL_STORAGE_PARAMETER_KEY);
    }

    @Test
    void listensForTheLocalStorageMessageTheBootCodeSends() {
        assertEquals(Set.of("LocalStorage"), new LocalStorageWSMessageReceiver().messageNames());
    }

    @Test
    void aKnownBrowserIsPlacedInTheBroadcastGroupOfItsOwnKeyAndNothingNewIsIssued() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            String known = UUID.randomUUID().toString();
            WebSocketMessageReceiver<?> message = message(new HashMap<>(Map.of(LOCAL_STORAGE_PARAMETER_KEY, known)));

            receive(message);

            assertEquals(known, message.getBroadcastGroup());
            assertEquals(known, registeredKey());
            assertTrue(CallScopeFixture.published().isEmpty(), "no key must be pushed to a browser that already has one");
        });
    }

    @Test
    void aBrowserWithoutAKeyIsIssuedOneThroughItsOwnGroup() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> message = message(new HashMap<>());

            receive(message);

            String group = message.getBroadcastGroup();
            assertNotNull(group);
            assertDoesNotThrow(() -> UUID.fromString(group));
            assertEquals(group, registeredKey());
            assertEquals(1, CallScopeFixture.published().size());
            CallScopeFixture.Published sent = CallScopeFixture.published().getFirst();
            assertTrue(sent.address().endsWith(group), sent.address());
            assertTrue(sent.body().contains("\"" + LOCAL_STORAGE_PARAMETER_KEY + "\" : \"" + group + "\""), sent.body());
        });
    }

    @Test
    void aMessageThatCarriesNoLocalStorageAtAllStillGetsAKey() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> message = message(null);

            receive(message);

            assertDoesNotThrow(() -> UUID.fromString(message.getBroadcastGroup()));
            assertEquals(1, CallScopeFixture.published().size());
        });
    }

    @Test
    void eachAnonymousBrowserGetsADifferentKey() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> first = message(new HashMap<>());
            WebSocketMessageReceiver<?> second = message(new HashMap<>());

            receive(first);
            receive(second);

            assertNotEquals(first.getBroadcastGroup(), second.getBroadcastGroup());
        });
    }

    @Test
    void aMalformedLocalStoragePayloadIsIgnoredWithoutFailingTheSocket() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> message = message("this is not a map");

            assertDoesNotThrow(() -> receive(message));

            assertNull(message.getBroadcastGroup());
            assertNull(registeredKey());
            assertTrue(CallScopeFixture.published().isEmpty());
        });
    }

    @Test
    void aDisabledReceiverDoesNothing() throws Exception {
        LocalStorageWSMessageReceiver.setEnabled(false);
        assertFalse(LocalStorageWSMessageReceiver.isEnabled());
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> message = message(new HashMap<>());

            receive(message);

            assertNull(message.getBroadcastGroup());
            assertNull(registeredKey());
            assertTrue(CallScopeFixture.published().isEmpty());
        });
    }

    private static final java.util.List<Object> TAMPERED_KEYS = java.util.Arrays.asList("Everyone", "../../admin", "", "   ", "not-a-uuid", "1-1-1-1-1",
            UUID.randomUUID() + "x", "{" + UUID.randomUUID() + "}", "١٢٣٤٥٦٧٨-1234-1234-1234-123456789abc",
            42, true, java.util.List.of("a"), Map.of("a", "b"), null);

    @Test
    void aKeyThatIsNotAUuidIsNeverJoinedAsABroadcastGroupAndTheBrowserIsIssuedAFreshOne() throws Exception {
        for (Object tampered : TAMPERED_KEYS) {
            CallScopeFixture.inCallScope(() -> {
                Map<String, Object> storage = new HashMap<>();
                storage.put(LOCAL_STORAGE_PARAMETER_KEY, tampered);
                WebSocketMessageReceiver<?> message = message(storage);

                receive(message);

                String group = message.getBroadcastGroup();
                String what = String.valueOf(tampered);
                assertNotNull(group, what);
                assertNotEquals(what, group, "a client supplied name must never become a broadcast group: " + what);
                assertEquals(group, UUID.fromString(group).toString(), what);
                assertEquals(group, registeredKey(), what);
                assertEquals(1, CallScopeFixture.published().size(), "the replacement key is pushed to the browser: " + what);
                assertTrue(CallScopeFixture.published().getFirst().address().endsWith(group), what);
            });
        }
    }

    @Test
    void aUpperCaseKeyIsTheSameIdentityAsTheLowerCaseOneIssued() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            String issued = UUID.randomUUID().toString();
            WebSocketMessageReceiver<?> message = message(new HashMap<>(Map.of(LOCAL_STORAGE_PARAMETER_KEY, issued.toUpperCase())));

            receive(message);

            assertEquals(issued, message.getBroadcastGroup());
            assertTrue(CallScopeFixture.published().isEmpty());
        });
    }

    @Test
    void aNullKeyValueIsIssuedAKeyInsteadOfBeingSilentlyDropped() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            Map<String, Object> storage = new HashMap<>();
            storage.put(LOCAL_STORAGE_PARAMETER_KEY, null);
            WebSocketMessageReceiver<?> message = message(storage);

            receive(message);

            assertNotNull(message.getBroadcastGroup());
            assertEquals(1, CallScopeFixture.published().size());
        });
    }

    @Test
    void messagesWithoutADataMapDoNotFailTheSocketOrIssueAKey() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            WebSocketMessageReceiver<?> message = new WebSocketMessageReceiver<>("LocalStorage", null);

            assertDoesNotThrow(() -> receive(message));

            assertNull(message.getBroadcastGroup());
            assertTrue(CallScopeFixture.published().isEmpty());
        });
    }
}
