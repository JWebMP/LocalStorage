package com.jwebmp.plugins.security.localstorage.implementations;

import com.guicedee.client.services.websocket.WebSocketMessageReceiver;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootConstructorBody;
import com.jwebmp.plugins.security.localstorage.LocalStoragePageConfigurator;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;
import static org.junit.jupiter.api.Assertions.*;

/** The TypeScript the configurator emits and the Java receiver have to agree on the message name and payload field. */
class LocalStorageBootContractTest {
    @Test
    void theMessageTheBrowserSendsIsOneTheReceiverHandlesAndItsPayloadFieldIsUnderstood() throws Exception {
        String body = LocalStoragePageConfigurator.class.getAnnotation(NgBootConstructorBody.class).value();
        Matcher send = Pattern.compile("send\\('([^']+)',\\{\\},'([^']+)'\\)").matcher(body);
        assertTrue(send.find(), body);
        String messageName = send.group(1);
        String payloadField = send.group(2);

        LocalStorageWSMessageReceiver receiver = new LocalStorageWSMessageReceiver();
        assertTrue(receiver.messageNames().contains(messageName));

        CallScopeFixture.inCallScope(() -> {
            String known = UUID.randomUUID().toString();
            Map<String, Object> data = new HashMap<>();
            data.put(payloadField, new HashMap<>(Map.of(LOCAL_STORAGE_PARAMETER_KEY, known)));
            WebSocketMessageReceiver<?> message = new WebSocketMessageReceiver<>(messageName, data);

            receiver.receiveMessage(message).await().indefinitely();

            assertEquals(known, message.getBroadcastGroup(), "the browser's own key must be honoured, not replaced");
        });
    }
}
