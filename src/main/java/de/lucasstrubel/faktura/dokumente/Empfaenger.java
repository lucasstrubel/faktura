package de.lucasstrubel.faktura.dokumente;

import de.lucasstrubel.faktura.gemeinsam.Laender;
import de.lucasstrubel.faktura.kunden.Kunde;

/**
 * Anschrift und USt-IdNr. des Kunden als Snapshot am Beleg (A-F-38), in
 * denselben Bestandteilen, die EN 16931 für den Käufer verlangt. Belege vor
 * Version 3.3 kennen nur den einzeiligen Anschriftstext und tragen
 * {@code null}.
 *
 * @param strasse Straße und Hausnummer
 * @param plz     Postleitzahl; {@code null}, wenn das Land keine führt
 * @param ort     Ort
 * @param land    ISO-3166-1-Code, z. B. {@code AT}
 * @param ustIdNr USt-IdNr. des Kunden (optional)
 */
public record Empfaenger(String strasse, String plz, String ort, String land, String ustIdNr) {

    static Empfaenger aus(Kunde kunde) {
        return new Empfaenger(kunde.getStrasse(), kunde.getPlz(), kunde.getOrt(),
                kunde.getLand(), kunde.getUstIdNr());
    }

    /**
     * Empfänger eines Belegs; ein Beleg vor Version 3.3 erhält ihn aus den
     * Stammdaten, solange der Kunde noch dieselbe Anschrift hat. Sonst bleibt
     * er unbekannt ({@code null}): Das heutige Land eines umgezogenen Kunden
     * sagt nichts über den alten Beleg aus (C-F-06). Die USt-IdNr. gehört zum
     * Unternehmen statt zur Anschrift und kommt nur bei unverändertem Namen mit;
     * nach einer Umfirmierung wäre es die eines anderen Käufers.
     */
    static Empfaenger ermittle(Dokument dokument, Kunde kunde) {
        if (dokument.getEmpfaenger() != null) {
            return dokument.getEmpfaenger();
        }
        if (kunde == null || !kunde.anschriftOhneLand().equals(dokument.getKundeAnschrift())) {
            return null;
        }
        Empfaenger heutiger = aus(kunde);
        return kunde.getName().equals(dokument.getKundeName()) ? heutiger
                : new Empfaenger(heutiger.strasse(), heutiger.plz(), heutiger.ort(), heutiger.land(), null);
    }

    /** {@code PLZ Ort}, ohne PLZ nur der Ort. */
    String plzOrt() {
        return plz == null ? ort : plz + " " + ort;
    }

    boolean ausland() {
        return Laender.istAusland(land);
    }
}
