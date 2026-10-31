package ru.privatenull.pnseller.shop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketMathTest {

    @Test
    void noPressureMeansFullPrice() {
        assertEquals(1.0, MarketMath.factor(0, 2048, 0.4));
    }

    @Test
    void sensitivityHalvesButFloorHolds() {
        assertEquals(0.5, MarketMath.factor(2048, 2048, 0.1), 1e-9);
        assertEquals(0.4, MarketMath.factor(1_000_000, 2048, 0.4), 1e-9);
    }

    @Test
    void pressureFadesWithTime() {
        assertEquals(488.0, MarketMath.decayed(1000, 3_600_000L, 512), 1e-9);
        assertEquals(0.0, MarketMath.decayed(100, 7_200_000L, 512), 1e-9);
        assertTrue(MarketMath.minutesToRecover(512, 512) == 60L);
    }
}
