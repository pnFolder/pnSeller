package ru.privatenull.pnseller.quest;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestsParseTest {

    private static final String SOURCE = """
            lines:
              second:
                order: 1
                name: Second
                requires: [first]
                quests:
                  only: { goals: { any: 5 } }
              first:
                order: 0
                name: First
                mode: SEQUENTIAL
                repeat: DAILY
                quests:
                  b: { order: 1, goals: { farm/wheat: 10 } }
                  a: { order: 0, goals: { 'cat:farm': 20, earn: 100 }, reward: { money: 50, bonus: 1.5 } }
                  fin: { order: 2, extra: true, repeat: ONCE, goals: { any: 1 } }
                  empty: { goals: {} }
                  "bad id": { goals: { any: 1 } }
              "bad.line":
                quests:
                  x: { goals: { any: 1 } }
            """;

    private static Map<String, Quests.Line> parse() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(SOURCE);
        return Quests.parse(yaml, Logger.getLogger("test"));
    }

    @Test
    void linesAreOrderedAndBrokenOnesSkipped() throws Exception {
        Map<String, Quests.Line> lines = parse();
        assertEquals(java.util.List.of("first", "second"), java.util.List.copyOf(lines.keySet()));
        assertEquals(java.util.List.of("first"), lines.get("second").requires());
        assertNull(lines.get("bad.line"));
    }

    @Test
    void questsKeepOrderRepeatAndExtra() throws Exception {
        Quests.Line first = parse().get("first");
        assertEquals(java.util.List.of("a", "b", "fin"), first.quests().stream().map(Quests.Quest::id).toList());
        assertEquals(Quests.Repeat.DAILY, first.quests().get(0).repeat());
        assertEquals(Quests.Repeat.ONCE, first.quests().get(2).repeat());
        assertTrue(first.quests().get(2).extra());
        assertEquals(java.util.List.of("a", "b"), first.main().stream().map(Quests.Quest::id).toList());
        assertEquals("first/a", first.quests().get(0).key());
    }

    @Test
    void rewardIsRead() throws Exception {
        Quests.Reward reward = parse().get("first").quests().get(0).reward();
        assertEquals(50.0, reward.money());
        assertEquals(1.5, reward.bonus());
        assertEquals("vault", reward.currency());
        assertFalse(reward.empty());
        assertTrue(parse().get("first").quests().get(1).reward().empty());
    }

    @Test
    void goalsMatchSalesTheRightWay() throws Exception {
        Quests.Quest quest = parse().get("first").quests().get(0);
        Quests.Goal category = quest.goals().get(0);
        Quests.Goal earn = quest.goals().get(1);
        assertTrue(category.category());
        assertEquals("farm", category.categoryId());
        assertTrue(category.matches("farm", "farm/wheat"));
        assertFalse(category.matches("ores", "ores/coal"));
        assertTrue(earn.earn());
        assertFalse(earn.matches("farm", "farm/wheat"));
        Quests.Goal wheat = parse().get("first").quests().get(1).goals().get(0);
        assertTrue(wheat.product());
        assertTrue(wheat.matches("farm", "farm/wheat"));
        assertFalse(wheat.matches("farm", "farm/carrot"));
        assertTrue(new Quests.Goal(Quests.Goal.ANY, 1).matches("x", "x/y"));
        assertNotNull(Quests.Goal.categoryKey("farm"));
    }
}
