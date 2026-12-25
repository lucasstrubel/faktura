package de.lucasstrubel.faktura.dokumente;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Zentrale Fachlogik des Dokumentenzyklus (Pflichtenheft Teil A,
 * Kapitel 7): Belegerzeugung, Summenberechnung, Nummernvergabe,
 * Verknüpfung, Statusführung, Stornierung und PDF-Export. Wird von der
 * Programmoberfläche (Komponente D) über diese Schnittstelle genutzt.
 */
public interface DokumentService {

    /** Erstellt ein Angebot (F-01, F-02); {@code gueltigBis = null} → Datum + 30 Tage. */
    Angebot erstelleAngebot(String kundenNr, List<Positionsangabe> positionen, LocalDate gueltigBis);

    /** Erstellt eine Auftragsbestätigung ohne Vorgängerbeleg (F-05, F-06). */
    Auftragsbestaetigung erstelleAuftragsbestaetigung(String kundenNr, List<Positionsangabe> positionen);

    /** Erstellt einen Lieferschein ohne Vorgängerbeleg (F-08, F-09). */
    Lieferschein erstelleLieferschein(String kundenNr, List<Positionsangabe> positionen, LocalDate lieferdatum);

    /**
     * Erstellt eine Rechnung (F-11 bis F-15); {@code leistungsdatum = null} →
     * Rechnungsdatum (A-F-31), {@code zahlungsziel = null} →
     * Standard-Zahlungsziel 14 Kalendertage ab Rechnungsdatum (GR-06).
     */
    Rechnung erstelleRechnung(String kundenNr, List<Positionsangabe> positionen,
                              LocalDate rechnungsdatum, LocalDate leistungsdatum,
                              LocalDate zahlungsziel);

    /** Erstellt eine Rechnung mit Leistungsdatum = Rechnungsdatum. */
    default Rechnung erstelleRechnung(String kundenNr, List<Positionsangabe> positionen,
                                      LocalDate rechnungsdatum, LocalDate zahlungsziel) {
        return erstelleRechnung(kundenNr, positionen, rechnungsdatum, null, zahlungsziel);
    }

    /**
     * Erzeugt den Folgebeleg im Dokumentenzyklus (GR-05, F-22):
     * Angebot → Auftragsbestätigung → Lieferschein → Rechnung. Kunde,
     * Positionen und Mengen werden übernommen, die Rückreferenz gespeichert.
     * Gibt es bereits einen gültigen Folgebeleg, wird der Vorgang abgelehnt
     * (A-F-34) — sonst entstünden aus einem Lieferschein zwei Rechnungen.
     */
    Dokument erzeugeFolgebeleg(String belegnummer);

    /**
     * Wie {@link #erzeugeFolgebeleg(String)}; mit {@code weitererErlaubt} entsteht
     * nach ausdrücklicher Bestätigung auch ein weiterer Folgebeleg (A-F-34).
     */
    Dokument erzeugeFolgebeleg(String belegnummer, boolean weitererErlaubt);

    /** Nicht stornierte Folgebelege eines Belegs, ohne Stornorechnungen (A-F-34). */
    List<Dokument> gueltigeFolgebelege(String belegnummer);

    /**
     * Ändert ein Angebot, eine Auftragsbestätigung oder einen Lieferschein im
     * Status {@code ENTWURF} (A-F-35). Belegnummer, Belegdatum und
     * Rückreferenz bleiben; Kunden- und Ausstellerdaten werden aufgefrischt.
     * Rechnungen werden nicht geändert, sondern storniert und neu erstellt.
     *
     * @param datum „Gültig bis“ eines Angebots oder Lieferdatum eines
     *              Lieferscheins; {@code null} setzt den Standard ab Belegdatum
     */
    Dokument aendere(String belegnummer, String kundenNr, List<Positionsangabe> positionen, LocalDate datum);

    /**
     * Storniert ein Angebot, eine Auftragsbestätigung oder einen Lieferschein,
     * auch nach dem Versand (A-F-36); für Rechnungen gilt
     * {@link #storniere(String, boolean)}.
     */
    Dokument zieheZurueck(String belegnummer);

    /** Setzt den Belegstatus auf {@code VERSENDET}; danach gilt GR-02. */
    void versende(String belegnummer);

    /**
     * Storniert eine Rechnung, die den Kunden im Status {@code OFFEN} noch
     * nicht erreicht hat; siehe {@link #storniere(String, boolean)}.
     */
    Rechnung storniere(String rechnungsnummer);

    /**
     * Storniert eine Rechnung (F-19, F-20, A-F-29). Hat der Kunde sie noch
     * nicht, wird sie nur gekennzeichnet; eine versendete Rechnung oder eine
     * offene, die der Kunde schon hat, gleicht zusätzlich eine neue
     * Stornorechnung mit negativen Mengen aus (F-24).
     *
     * @param beimKunden {@code true}, wenn der Kunde eine Rechnung im Status
     *                   {@code OFFEN} bereits erhalten hat (Export, Druck und
     *                   Mail ändern den Status nicht); bei {@code VERSENDET}
     *                   ohne Bedeutung
     * @return die erzeugte Stornorechnung, oder die stornierte Rechnung
     *         selbst, wenn keine Stornorechnung nötig war
     */
    Rechnung storniere(String rechnungsnummer, boolean beimKunden);

    /**
     * Erfasst den Zahlungseingang einer offenen oder versendeten Rechnung
     * (A-F-28); das Datum liegt zwischen Rechnungsdatum und heute.
     */
    void markiereBezahlt(String rechnungsnummer, LocalDate bezahltAm);

    /** Nimmt einen irrtümlich erfassten Zahlungseingang zurück (A-F-28). */
    void nimmZahlungZurueck(String rechnungsnummer);

    List<Dokument> alleDokumente();

    /** Alle Rechnungen im Status {@code OFFEN} (F-20). */
    List<Rechnung> offeneRechnungen();

    /** Berechnet die Summen für die Wizard-Zusammenfassung (D-F-12), ohne zu speichern. */
    Summen berechneSummen(List<Positionsangabe> positionen);

    /** Exportiert den Beleg als PDF in das lokale Dateisystem (F-04, F-07, F-10, F-15). */
    void exportierePdf(String belegnummer, Path zielDatei);
}
