package ru.privatenull.pnseller.integration;

import java.util.Map;
import java.util.UUID;

/**
 * Live values pnSeller hands to pnLibrary: PlaceholderAPI placeholders and the support report.
 * Methods may be called from any thread and must answer immediately.
 */
public interface RuntimeData {

    /** Items the player has sold in total. */
    long soldItems(UUID playerId);

    /** What the player has earned in a currency ("vault", "playerpoints"), as text. Unknown values are "0". */
    String earned(UUID playerId, String currency);

    /** Number of loaded categories. */
    int categoryCount();

    /** Number of loaded products. */
    int productCount();

    String version();

    /** Summary for the /pn debug support report. Must not contain secrets. */
    Map<String, Object> diagnostics();
}
