package de.lucasstrubel.faktura.gui;

import de.lucasstrubel.faktura.dokumente.Belegtyp;
import de.lucasstrubel.faktura.dokumente.Dokument;
import de.lucasstrubel.faktura.dokumente.DokumentService;
import de.lucasstrubel.faktura.dokumente.DokumentStatus;
import de.lucasstrubel.faktura.dokumente.Rechnung;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Dialogführung der Dokumentliste (D-F-06 bis F-08, F-14, F-15):
 * Statusfilter, verfügbare Aktionen je Beleg und Stornierung nach
 * Bestätigung. GUI-frei und damit ohne Oberfläche testbar.
 */
public class DokumentListenController {

    /** Feste Locale: Die Suche soll unabhängig von der Systemeinstellung gleich wirken. */
    private static final Locale LOKAL = Locale.ROOT;

    private final DokumentService dokumentService;

    public DokumentListenController(DokumentService dokumentService) {
        this.dokumentService = dokumentService;
    }

    /** Dokumentliste, optional nach Status gefiltert (F-06); {@code null} = alle. */
    public List<Dokument> gefiltert(DokumentStatus statusFilter) {
        return gefiltert(statusFilter, null);
    }

    /**
     * Dokumentliste nach Status <em>und</em> Suchbegriff (F-06). Gesucht wird
     * ohne Rücksicht auf Groß-/Kleinschreibung in Belegnummer und Kundenname;
     * ein leerer Begriff filtert nicht.
     */
    public List<Dokument> gefiltert(DokumentStatus statusFilter, String suchbegriff) {
        String begriff = suchbegriff == null ? "" : suchbegriff.strip().toLowerCase(LOKAL);
        return dokumentService.alleDokumente().stream()
                .filter(d -> statusFilter == null || d.getStatus() == statusFilter)
                .filter(d -> begriff.isEmpty() || passt(d, begriff))
                .toList();
    }

    private static boolean passt(Dokument dokument, String begriff) {
        return enthaelt(dokument.getBelegnummer(), begriff)
                || enthaelt(dokument.getKundeName(), begriff)
                || enthaelt(dokument.getKundenReferenz(), begriff);
    }

    private static boolean enthaelt(String wert, String begriff) {
        return wert != null && wert.toLowerCase(LOKAL).contains(begriff);
    }

    /**
     * Verfügbare Aktionen je Beleg: <i>Stornieren</i> und <i>Als bezahlt
     * markieren</i> für offene oder versendete, noch unbezahlte Rechnungen,
     * die nicht selbst Stornorechnung sind (F-14, A-F-28, A-F-29);
     * inhaltliche Änderungen nur solange der Beleg nicht versendet/storniert
     * ist (F-08, GR-02); PDF-Export immer. Eine bezahlte Rechnung erlaubt
     * stattdessen, den Zahlungseingang zurückzunehmen (A-F-28). Die Vorstufen
     * der Rechnung sind als Entwurf bearbeitbar (A-F-35) und lassen sich auch
     * nach dem Versand stornieren (A-F-36).
     */
    public BelegAktionen aktionenFuer(Dokument dokument) {
        boolean offeneForderung = dokument instanceof Rechnung rechnung
                && (rechnung.getStatus() == DokumentStatus.OFFEN
                    || rechnung.getStatus() == DokumentStatus.VERSENDET)
                && !rechnung.istBezahlt()
                && !rechnung.istStornorechnung();
        boolean aenderbar = dokument.getStatus() == DokumentStatus.ENTWURF
                || dokument.getStatus() == DokumentStatus.OFFEN;
        boolean bezahlt = dokument instanceof Rechnung rechnung && rechnung.istBezahlt();
        boolean gueltigeVorstufe = !(dokument instanceof Rechnung)
                && dokument.getStatus() != DokumentStatus.STORNIERT;
        boolean bearbeitbar = gueltigeVorstufe && dokument.getStatus() == DokumentStatus.ENTWURF;
        return new BelegAktionen(offeneForderung || gueltigeVorstufe, aenderbar, true,
                offeneForderung, bezahlt, bearbeitbar, gueltigeVorstufe);
    }

    /**
     * Rückfrage vor einem weiteren Folgebeleg (A-F-34, D-F-26): nennt den
     * bereits vorhandenen, gültigen Folgebeleg.
     *
     * @return der Fragetext oder {@code null}, wenn noch kein gültiger Folgebeleg existiert
     */
    public String rueckfrageFolgebeleg(Dokument dokument) {
        List<Dokument> vorhandene = dokumentService.gueltigeFolgebelege(dokument.getBelegnummer());
        if (vorhandene.isEmpty()) {
            return null;
        }
        String frage = "Aus " + dokument.getBelegnummer() + " ist bereits entstanden: "
                + vorhandene.stream()
                        .map(d -> d.belegtyp().anzeigename() + " " + d.getBelegnummer())
                        .collect(Collectors.joining(", ")) + ".\n\n";
        if (dokument.belegtyp() == Belegtyp.LIEFERSCHEIN) {
            frage += "Eine weitere Rechnung berechnet dem Kunden dieselbe Lieferung noch einmal "
                    + "und verbraucht eine Rechnungsnummer. ";
        }
        return frage + "Trotzdem einen weiteren Folgebeleg erzeugen?";
    }

    /**
     * Erzeugt den Folgebeleg (GR-05). {@code weitererErlaubt} steht für die
     * bejahte Rückfrage aus {@link #rueckfrageFolgebeleg(Dokument)}.
     */
    public Meldung erzeugeFolgebeleg(Dokument dokument, boolean weitererErlaubt) {
        try {
            Dokument folgebeleg = dokumentService.erzeugeFolgebeleg(
                    dokument.getBelegnummer(), weitererErlaubt);
            return Meldung.erfolg(folgebeleg.belegtyp().anzeigename() + " "
                    + folgebeleg.getBelegnummer() + " wurde aus " + dokument.getBelegnummer()
                    + " erzeugt.");
        } catch (RuntimeException e) {
            return FxMeldung.zuMeldung(e);
        }
    }

    /**
     * Text der Rückfrage vor dem Stornieren (F-15, D-F-27): Rechnungsnummer,
     * Bruttosumme und die Folge. Bei einer offenen Rechnung fragt er, ob der
     * Kunde sie schon hat — der Status allein belegt das nicht (A-F-29).
     */
    public static String rueckfrageStornierung(Dokument dokument) {
        String frage = "Rechnung " + dokument.getBelegnummer() + " über "
                + TabellenFormat.betrag(dokument.getSummeBrutto()) + " (brutto) ";
        if (dokument.getStatus() == DokumentStatus.VERSENDET) {
            return frage + "wirklich stornieren?\n\nDie Rechnung wurde bereits versendet. Es wird eine "
                    + "Stornorechnung mit negativen Beträgen erstellt, die Sie dem Kunden zusenden (A-F-29).";
        }
        return frage + "wird storniert.\n\nHat der Kunde diese Rechnung bereits erhalten, etwa als PDF, "
                + "Ausdruck oder per E-Mail? Dann wird zusätzlich eine Stornorechnung mit negativen "
                + "Beträgen erstellt, die Sie ihm zusenden (A-F-29).";
    }

    /**
     * Storniert erst nach Bestätigung der Anwender:in (F-15); ohne
     * Bestätigung erfolgt kein Aufruf an die Fachkomponente. Liegt die
     * Rechnung beim Kunden, nennt die Meldung die neu erzeugte Stornorechnung,
     * die ihm zugestellt werden muss (A-F-29).
     */
    public Meldung storniere(String rechnungsnummer, boolean bestaetigt, boolean beimKunden) {
        if (!bestaetigt) {
            return null;
        }
        try {
            Rechnung ergebnis = dokumentService.storniere(rechnungsnummer, beimKunden);
            String meldung = "Die Rechnung " + rechnungsnummer + " wurde storniert"
                    + protokoll(rechnungsnummer) + ".";
            if (ergebnis != null && ergebnis.istStornorechnung()) {
                meldung += " Die Stornorechnung " + ergebnis.getBelegnummer()
                        + " wurde erstellt — bitte dem Kunden zusenden.";
            }
            return Meldung.erfolg(meldung);
        } catch (ValidierungsException e) {
            return Meldung.fehler(e.getFeldname(), e.getMessage());
        } catch (IllegalStateException e) {
            return Meldung.fehler(null, e.getMessage());
        }
    }

    /** Text der Rückfrage vor dem Stornieren eines Belegs, der keine Rechnung ist (A-F-36, D-F-30). */
    public static String rueckfrageRueckzug(Dokument dokument) {
        String frage = dokument.belegtyp().anzeigename() + " " + dokument.getBelegnummer() + " für "
                + dokument.getKundeName() + " wirklich stornieren?\n\nDer Beleg bleibt gekennzeichnet "
                + "erhalten und lässt sich danach weder ändern noch weiterführen.";
        return dokument.getStatus() == DokumentStatus.VERSENDET
                ? frage + " Der Kunde hat ihn bereits; bitte informieren Sie ihn selbst." : frage;
    }

    /** Storniert Angebot, Auftragsbestätigung oder Lieferschein nach Bestätigung (A-F-36, D-F-30). */
    public Meldung zieheZurueck(Dokument dokument, boolean bestaetigt) {
        if (!bestaetigt) {
            return null;
        }
        try {
            Dokument storniert = dokumentService.zieheZurueck(dokument.getBelegnummer());
            return Meldung.erfolg(storniert.belegtyp().anzeigename() + " "
                    + storniert.getBelegnummer() + " wurde storniert.");
        } catch (RuntimeException e) {
            return FxMeldung.zuMeldung(e);
        }
    }

    /** Erfasst den Zahlungseingang einer Rechnung (A-F-28). */
    public Meldung markiereBezahlt(String rechnungsnummer, LocalDate bezahltAm) {
        try {
            dokumentService.markiereBezahlt(rechnungsnummer, bezahltAm);
            return Meldung.erfolg("Der Zahlungseingang für " + rechnungsnummer + " wurde erfasst.");
        } catch (ValidierungsException e) {
            return Meldung.fehler(e.getFeldname(), e.getMessage());
        } catch (IllegalStateException e) {
            return Meldung.fehler(null, e.getMessage());
        }
    }

    /**
     * Nimmt einen irrtümlich erfassten Zahlungseingang nach Bestätigung zurück
     * (A-F-28, D-F-28); ohne Bestätigung geschieht nichts.
     */
    public Meldung nimmZahlungZurueck(String rechnungsnummer, boolean bestaetigt) {
        if (!bestaetigt) {
            return null;
        }
        try {
            dokumentService.nimmZahlungZurueck(rechnungsnummer);
            return Meldung.erfolg("Der Zahlungseingang für " + rechnungsnummer
                    + " wurde zurückgenommen; die Rechnung ist wieder offen.");
        } catch (RuntimeException e) {
            return FxMeldung.zuMeldung(e);
        }
    }

    /**
     * Liest das Storno-Protokoll (Datum, Benutzer) aus dem gespeicherten Beleg
     * für die Erfolgsmeldung (BA-14); leer, falls nicht ermittelbar.
     */
    private String protokoll(String rechnungsnummer) {
        return dokumentService.alleDokumente().stream()
                .filter(d -> d instanceof Rechnung && d.getBelegnummer().equals(rechnungsnummer))
                .map(d -> (Rechnung) d)
                .filter(r -> r.getStorniertAm() != null)
                .findFirst()
                .map(r -> " am " + TabellenFormat.datum(r.getStorniertAm())
                        + (r.getStorniertVon() == null ? "" : " durch " + r.getStorniertVon()))
                .orElse("");
    }
}
