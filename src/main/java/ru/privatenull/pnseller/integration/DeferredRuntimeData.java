package ru.privatenull.pnseller.integration;

import java.util.Map;
import java.util.UUID;

/**
 * Runtime values for pnLibrary that exist before the categories are loaded: pnSeller registers with pnLibrary first,
 * so that scheduling is ready for the whole start, and plugs the real data in once it is built.
 */
public final class DeferredRuntimeData implements RuntimeData {

    private final String version;
    private volatile RuntimeData target;

    public DeferredRuntimeData(String version) {
        this.version = version;
    }

    public void set(RuntimeData target) {
        this.target = target;
    }

    @Override
    public long soldItems(UUID playerId) {
        RuntimeData current = target;
        return current == null ? 0L : current.soldItems(playerId);
    }

    @Override
    public String earned(UUID playerId, String currency) {
        RuntimeData current = target;
        return current == null ? "0" : current.earned(playerId, currency);
    }

    @Override
    public int categoryCount() {
        RuntimeData current = target;
        return current == null ? 0 : current.categoryCount();
    }

    @Override
    public int productCount() {
        RuntimeData current = target;
        return current == null ? 0 : current.productCount();
    }

    @Override
    public String version() {
        return version;
    }

    @Override
    public Map<String, Object> diagnostics() {
        RuntimeData current = target;
        return current == null ? Map.of("state", "starting") : current.diagnostics();
    }
}
