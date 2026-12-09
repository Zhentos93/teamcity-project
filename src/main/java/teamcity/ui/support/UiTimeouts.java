package teamcity.ui.support;

import java.time.Duration;

public final class UiTimeouts {
    public static final Duration PAGE_READY = Duration.ofSeconds(30);
    public static final Duration REPOSITORY_IMPORT = Duration.ofMinutes(2);
    public static final Duration FIRST_BUILD_APPEAR = Duration.ofMinutes(1);

    private UiTimeouts() {
    }
}
