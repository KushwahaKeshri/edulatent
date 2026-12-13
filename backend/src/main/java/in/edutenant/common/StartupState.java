package in.edutenant.common;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/**
 * Says whether start-up has finished. The web server begins answering a second or two
 * before the first-run accounts are written, so a script (or a person) that opens the
 * page the instant the port responds would otherwise be told their password is wrong.
 * The health check reports this, so "ready" means genuinely ready.
 */
@Component
public class StartupState {

    private final AtomicBoolean ready = new AtomicBoolean(false);

    public void markReady() {
        ready.set(true);
    }

    public boolean isReady() {
        return ready.get();
    }
}
