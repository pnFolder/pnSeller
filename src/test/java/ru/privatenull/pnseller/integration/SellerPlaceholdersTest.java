package ru.privatenull.pnseller.integration;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.placeholders.PlaceholderService;
import org.pnfolder.pnlibrary.api.placeholders.PlaceholderValue;
import org.pnfolder.pnlibrary.api.placeholders.info.ViewerInfo;

import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellerPlaceholdersTest {
    private final Map<String, PlaceholderValue> values = new LinkedHashMap<>();
    private final Map<String, String> prefixes = new LinkedHashMap<>();
    private final UUID player = UUID.randomUUID();

    private void register(RuntimeData data) {
        PlaceholderService service = (PlaceholderService) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {PlaceholderService.class}, (proxy, method, args) -> {
                    if (method.getName().equals("value") && args.length == 5) {
                        values.put((String) args[0], (PlaceholderValue) args[4]);
                        prefixes.put((String) args[0], (String) args[2]);
                        return (AutoCloseable) () -> { };
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        SellerPlaceholders.register(service, data);
    }

    private Object read(String address, UUID viewer) {
        return values.get(address).get(new ViewerInfo(viewer, ViewerInfo.DEFAULT_LANGUAGE, true));
    }

    @Test
    void oldAddressesAreAllRegisteredUnderPnsellerPrefix() {
        register(new FakeData(false));

        assertTrue(values.keySet().containsAll(java.util.List.of("sold", "earned.vault", "earned.playerpoints",
                "categories", "products", "version")));
        assertTrue(prefixes.values().stream().allMatch("pnseller"::equals));
    }

    @Test
    void valuesComeFromRuntimeData() {
        register(new FakeData(false));

        assertEquals("7", read("sold", player));
        assertEquals("12.50", read("earned.vault", player));
        assertEquals("12.50", read("earned.money", player));
        assertEquals("3", read("categories", player));
        assertEquals("9", read("products", null));
        assertEquals("1.2.3", read("version", null));
    }

    @Test
    void missingValueShowsZeroLikeTheOldFallback() {
        register(new FakeData(true));

        assertEquals("0", read("sold", player));
        assertEquals("0", read("earned.vault", player));
        assertEquals("0", read("categories", player));
        assertEquals("0", read("products", player));
    }

    private static final class FakeData implements RuntimeData {
        private final boolean broken;

        FakeData(boolean broken) {
            this.broken = broken;
        }

        private void check() {
            if (broken) throw new IllegalStateException("нет данных");
        }

        @Override public long soldItems(UUID playerId) { check(); return 7; }
        @Override public String earned(UUID playerId, String currency) { check(); return "12.50"; }
        @Override public int categoryCount() { check(); return 3; }
        @Override public int productCount() { check(); return 9; }
        @Override public String version() { return "1.2.3"; }
        @Override public Map<String, Object> diagnostics() { return Map.of(); }
    }
}
