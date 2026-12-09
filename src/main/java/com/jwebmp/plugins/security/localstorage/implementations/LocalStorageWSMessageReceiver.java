package com.jwebmp.plugins.security.localstorage.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import com.guicedee.client.services.websocket.IGuicedWebSocket;
import com.guicedee.client.services.websocket.WebSocketMessageReceiver;
import com.guicedee.client.services.websocket.IWebSocketMessageReceiver;
import io.smallrye.mutiny.Uni;
import com.jwebmp.core.base.ajax.AjaxResponse;
import lombok.extern.java.Log;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

import static com.jwebmp.interception.services.StaticStrings.LOCAL_STORAGE_PARAMETER_KEY;

@Log
public class LocalStorageWSMessageReceiver implements IWebSocketMessageReceiver<Void, LocalStorageWSMessageReceiver> {
    private static boolean enabled = true;

    /**
     * Whether incoming {@code LocalStorage} messages are processed.
     *
     * @return true when the receiver is active (the default)
     */
    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Switches processing of incoming {@code LocalStorage} messages on or off; while off the receiver neither
     * registers a socket group nor issues a key.
     *
     * @param enabled true to process messages
     */
    public static void setEnabled(boolean enabled) {
        LocalStorageWSMessageReceiver.enabled = enabled;
    }

    @Override
    public Set<String> messageNames() {
        Set<String> messageNames = new HashSet<>();
        messageNames.add("LocalStorage");
        return messageNames;
    }

    @Override
    public Uni<Void> receiveMessage(WebSocketMessageReceiver<?> messageReceiver) throws SecurityException {
        if (!enabled) {
            return Uni.createFrom().voidItem();
        }
        return Uni.createFrom()
                .item(messageReceiver)
                .onItem()
                .invoke(mr -> {
                    try {
                        IGuicedWebSocket socket = IGuiceContext.get(IGuicedWebSocket.class);
                        Map<String, Object> map = mr.getData();
                        boolean found = false;
                        CallScopeProperties callScopeProperties = IGuiceContext.get(CallScopeProperties.class);
                        if (map.containsKey("localStorage")) {
                            Map<String, Object> localStorage = (Map<String, Object>) map.get("localStorage");
                            if (localStorage.containsKey(LOCAL_STORAGE_PARAMETER_KEY)) {
                                found = true;
                                String sessionKey = localStorage
                                        .get(LOCAL_STORAGE_PARAMETER_KEY)
                                        .toString();
                                LocalStorageWSMessageReceiver.log.log(
                                        Level.FINER, "Web socket local storage - " + LOCAL_STORAGE_PARAMETER_KEY);
                                mr.setBroadcastGroup(sessionKey);
                                callScopeProperties.getProperties().put(LOCAL_STORAGE_PARAMETER_KEY, sessionKey);
                                socket.addToGroup(sessionKey);
                            }
                        }
                        if (!found) {
                            String sessionUUID = UUID.randomUUID().toString();
                            AjaxResponse<?> newKey = new AjaxResponse<>();
                            newKey.getLocalStorage().put(LOCAL_STORAGE_PARAMETER_KEY, sessionUUID);
                            callScopeProperties.getProperties().put(LOCAL_STORAGE_PARAMETER_KEY, sessionUUID);
                            socket.addToGroup(sessionUUID);
                            socket.broadcastMessage(sessionUUID, newKey.toString());
                            mr.setBroadcastGroup(sessionUUID);
                        }

                    } catch (Exception e) {
                        LocalStorageWSMessageReceiver.log.log(
                                Level.WARNING, "Unable to check for local storage key", e);
                    }
                })
                .replaceWithVoid();
    }

    // @Override
    public void onError(Throwable t, IGuicedWebSocket socket) {}

    // @Override
    public boolean enabled() {
        return LocalStorageWSMessageReceiver.enabled;
    }
}
