package com.jwebmp.plugins.security.localstorage;

import com.jwebmp.core.Page;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootConstructorBody;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootConstructorParameter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalStoragePageConfiguratorTest {
    @Test
    void isOnByDefaultAndCanBeSwitchedOff() {
        LocalStoragePageConfigurator configurator = new LocalStoragePageConfigurator();
        assertTrue(configurator.isLocalStorage());
        assertTrue(configurator.enabled());

        configurator.setLocalStorage(false);

        assertFalse(configurator.isLocalStorage());
        assertFalse(configurator.enabled(), "the page framework asks enabled() before applying a configurator");

        configurator.setLocalStorage(true);
        assertTrue(configurator.enabled());
    }

    @Test
    void configuringAPageHandsTheSamePageBack() {
        Page<?> page = new Page<>();
        assertSame(page, new LocalStoragePageConfigurator().configure(page));
    }

    @Test
    void theAngularBootCodeInjectsTheSocketServiceAndAnnouncesLocalStorageToTheServer() {
        NgBootConstructorParameter parameter =
                LocalStoragePageConfigurator.class.getAnnotation(NgBootConstructorParameter.class);
        assertEquals("private socketClientService : SocketClientService", parameter.value());

        NgBootConstructorBody body = LocalStoragePageConfigurator.class.getAnnotation(NgBootConstructorBody.class);
        assertEquals("this.socketClientService.send('LocalStorage',{},'localStorage');", body.value());
        // the injected member name must be the one the statement uses
        assertTrue(body.value().startsWith("this.socketClientService."));
        assertTrue(body.sortOrder() < 100, "runs before the session storage announcement (sortOrder 105)");
    }
}
