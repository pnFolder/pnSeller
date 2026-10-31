package ru.privatenull.pnseller.seller;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every bundled schematic must parse and be usable for its seller type. */
class TemplatesTest {

    private static Template load(String id) throws Exception {
        try (InputStream stream = TemplatesTest.class.getResourceAsStream("/templates/" + id + ".yml")) {
            assertNotNull(stream, id + " is missing");
            return new Template(id, YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8)));
        }
    }

    @Test
    void bundledTemplatesAreUsable() throws Exception {
        for (String id : TemplateLibrary.BUNDLED) {
            Template template = load(id);
            Layout layout = template.layout();
            assertTrue(layout.rows() >= 1 && layout.rows() <= 6, id);
            switch (template.type()) {
                case SHOP -> assertTrue(layout.has(Layout.PRODUCT) || id.equals("blank"), id);
                case DEPOSIT -> assertTrue(layout.has(Layout.DEPOSIT) && layout.has(Layout.CONFIRM), id);
                case HUB -> assertTrue(layout.has(Layout.LINK), id);
            }
            assertTrue(!template.description().isEmpty(), id);
        }
    }

    @Test
    void shelvesAreDeclared() throws Exception {
        assertEquals(Seller.Shelf.MARKET, load("exchange").mode());
        assertEquals(Seller.Shelf.AUTO, load("classic").mode());
        assertEquals(SellerType.DEPOSIT, load("lite").type());
    }
}
