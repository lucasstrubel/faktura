package de.lucasstrubel.faktura.gemeinsam;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Länder als ISO-3166-1-Codes mit deutschem Namen (C-F-21). Die E-Rechnung
 * verlangt den Code (EN 16931, BT-55), Brief und Maske zeigen den Namen.
 */
public final class Laender {

    /** Voreinstellung und Land aller Kunden, zu denen nichts anderes bekannt ist. */
    public static final String DEUTSCHLAND = "DE";

    private static final Set<String> CODES = Set.of(Locale.getISOCountries());

    /** Mitgliedstaaten von EU und EFTA sowie Großbritannien: in der Auswahl vor dem Rest der Welt. */
    private static final Set<String> EUROPA = Set.of(
            "AT", "BE", "BG", "CH", "CY", "CZ", "DK", "EE", "ES", "FI", "FR", "GB", "GR", "HR",
            "HU", "IE", "IS", "IT", "LI", "LT", "LU", "LV", "MT", "NL", "NO", "PL", "PT", "RO",
            "SE", "SI", "SK");

    private static final List<String> AUSWAHL = List.copyOf(baueAuswahl());

    private Laender() {
    }

    /** Alle Codes für die Auswahl: Deutschland, dann Europa, dann die übrigen, je nach Namen sortiert. */
    public static List<String> auswahl() {
        return AUSWAHL;
    }

    /** Deutscher Name des Landes; ein unbekannter Code wird unverändert angezeigt. */
    public static String name(String code) {
        return code == null ? "" : Locale.of("", code).getDisplayCountry(Locale.GERMAN);
    }

    public static boolean istBekannt(String code) {
        return code != null && CODES.contains(code);
    }

    /** Ohne Angabe gilt ein Kunde als inländisch. */
    public static boolean istAusland(String code) {
        return code != null && !DEUTSCHLAND.equals(code);
    }

    private static List<String> baueAuswahl() {
        Comparator<String> nachName = Comparator.comparing(Laender::name, Sortierung.DEUTSCH);
        List<String> uebrige = Arrays.stream(Locale.getISOCountries())
                .filter(code -> !DEUTSCHLAND.equals(code) && !EUROPA.contains(code))
                .sorted(nachName)
                .toList();
        return Stream.of(List.of(DEUTSCHLAND), EUROPA.stream().sorted(nachName).toList(), uebrige)
                .flatMap(List::stream)
                .toList();
    }
}
