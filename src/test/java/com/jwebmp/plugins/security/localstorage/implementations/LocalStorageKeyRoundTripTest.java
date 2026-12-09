package com.jwebmp.plugins.security.localstorage.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import com.guicedee.client.services.websocket.WebSocketMessageReceiver;
import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the local storage key contract. Unlike session storage, one name ({@code jwamsmk}) is used both when the
 * server pushes the key and when it reads it back, and the browser client mirrors pushed entries into
 * {@code window.localStorage} without renaming them, so the key round-trips. The test plays the browser's part with
 * the real WebSocket message deserialisation the angular binder uses.
 */
class LocalStorageKeyRoundTripTest {
    private static WebSocketMessageReceiver<?> browserMessage(String localStorageJson) throws Exception {
        String json = "{\"action\":\"LocalStorage\",\"data\":{\"guid\":\"" + UUID.randomUUID()
                + "\",\"localStorage\":" + localStorageJson + ",\"eventType\":\"localStorage\"}}";
        return IJsonRepresentation.getObjectMapper().readerFor(WebSocketMessageReceiver.class).readValue(json);
    }

    private static void receive(WebSocketMessageReceiver<?> message) {
        new LocalStorageWSMessageReceiver().receiveMessage(message).await().indefinitely();
    }

    @Test
    void theKeyTheServerPushesIsRecognisedWhenTheBrowserSendsItBack() throws Exception {
        CallScopeFixture.inCallScope(() -> {
            receive(browserMessage("{}"));
            Object issued = IGuiceContext.get(CallScopeProperties.class).getProperties().get(LOCAL_STORAGE_PARAMETER_KEY);
            assertNotNull(issued);

            // what the browser stores: every pushed entry of the "localStorage" section, under the pushed name
            Map<String, Object> pushed = IJsonRepresentation.getObjectMapper()
                    .readValue(CallScopeFixture.published().getFirst().body(), new TypeReference<Map<String, Object>>() {});
            @SuppressWarnings("unchecked")
            Map<String, String> browser = new HashMap<>((Map<String, String>) pushed.get("localStorage"));
            assertEquals(Map.of(LOCAL_STORAGE_PARAMETER_KEY, issued.toString()), browser);

            CallScopeFixture.published().clear();
            WebSocketMessageReceiver<?> next = browserMessage(
                    IJsonRepresentation.getObjectMapper().writeValueAsString(browser));
            receive(next);

            assertTrue(CallScopeFixture.published().isEmpty(), "the browser already has a key, none must be issued again");
            assertEquals(issued.toString(), next.getBroadcastGroup());
        });
    }
}
