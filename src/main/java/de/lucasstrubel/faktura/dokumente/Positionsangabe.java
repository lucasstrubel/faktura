package de.lucasstrubel.faktura.dokumente;

/**
 * Eingabedaten einer Belegposition: Produktreferenz und Menge.
 * Aus dieser Angabe erzeugt der {@link DokumentService} die
 * {@link Dokumentposition} mit Preis-/Steuersatz-Snapshot (GR-03).
 *
 * @param produktnummer       Nummer des Produkts
 * @param menge               Stückzahl, größer als 0
 * @param bestehendePosition  beim Bearbeiten eines Entwurfs der Index (ab 0) der
 *                            Position, deren Snapshot erhalten bleibt (A-F-35);
 *                            {@code null} übernimmt die aktuellen Produktdaten
 */
public record Positionsangabe(String produktnummer, int menge, Integer bestehendePosition) {

    /** Neue Position mit den aktuellen Produktdaten. */
    public Positionsangabe(String produktnummer, int menge) {
        this(produktnummer, menge, null);
    }
}
