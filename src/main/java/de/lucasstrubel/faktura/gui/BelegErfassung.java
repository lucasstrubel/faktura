package de.lucasstrubel.faktura.gui;

import de.lucasstrubel.faktura.dokumente.Angebot;
import de.lucasstrubel.faktura.dokumente.Belegtyp;
import de.lucasstrubel.faktura.dokumente.Dokument;
import de.lucasstrubel.faktura.dokumente.DokumentService;
import de.lucasstrubel.faktura.dokumente.Dokumentposition;
import de.lucasstrubel.faktura.dokumente.Lieferschein;
import de.lucasstrubel.faktura.dokumente.Positionsangabe;
import de.lucasstrubel.faktura.produkte.Produkt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Zustand und Ablauf der Belegmaske für Angebot, Auftragsbestätigung und
 * Lieferschein: neu erstellen (BA-09 bis BA-11) oder einen Entwurf ändern
 * (A-F-35, D-F-29). GUI-frei und damit im Modultest ohne Oberfläche prüfbar.
 */
public class BelegErfassung {

    /** Eine Zeile der Maske; {@code bestehend} ist der Index der Position im geänderten Beleg. */
    private record Zeile(String produktnummer, String bezeichnung, BigDecimal preis, int menge,
                         Integer bestehend) {

        String anzeige() {
            String text = menge + " x " + bezeichnung
                    + (produktnummer == null ? "" : " (" + produktnummer + ")");
            return preis == null ? text : text + " zu " + TabellenFormat.betrag(preis);
        }

        Zeile mitMenge(int neueMenge) {
            return new Zeile(produktnummer, bezeichnung, preis, neueMenge, bestehend);
        }
    }

    private final DokumentService dokumentService;
    /** Nummer des zu ändernden Entwurfs; {@code null} beim Erstellen. */
    private final String belegnummer;
    private final boolean kundeWaehlbar;
    private final LocalDate datumsvorgabe;
    private final List<Zeile> zeilen = new ArrayList<>();
    private boolean geaendert;

    public BelegErfassung(DokumentService dokumentService, Dokument vorhandener) {
        this.dokumentService = dokumentService;
        this.belegnummer = vorhandener == null ? null : vorhandener.getBelegnummer();
        this.kundeWaehlbar = vorhandener == null || vorhandener.getVorgaengerNr() == null;
        this.datumsvorgabe = switch (vorhandener) {
            case Angebot angebot -> angebot.getGueltigBis();
            case Lieferschein lieferschein -> lieferschein.getLieferdatum();
            case null, default -> null;
        };
        if (vorhandener != null) {
            int index = 0;
            for (Dokumentposition position : vorhandener.getPositionen()) {
                zeilen.add(new Zeile(position.getProduktReferenz(), position.getBezeichnung(),
                        position.getEinzelpreisNetto(), position.getMenge(), index++));
            }
        }
    }

    public boolean istBearbeitung() {
        return belegnummer != null;
    }

    /** Der Kunde eines Folgebelegs stammt aus dem Vorgänger und bleibt (GR-05). */
    public boolean kundeWaehlbar() {
        return kundeWaehlbar;
    }

    /** Vorbelegung des Datumsfelds: „Gültig bis“ oder Lieferdatum des Entwurfs. */
    public LocalDate datumsvorgabe() {
        return datumsvorgabe;
    }

    /** Positionen in Anzeigeform; behaltene zeigen ihren gespeicherten Preis. */
    public List<String> positionen() {
        return zeilen.stream().map(Zeile::anzeige).toList();
    }

    public int menge(int index) {
        return zeilen.get(index).menge();
    }

    public void fuegeHinzu(Produkt produkt, int menge) {
        zeilen.add(new Zeile(produkt.getProduktnummer(), produkt.getBezeichnung(),
                produkt.getEinzelpreisNetto(), menge, null));
        geaendert = true;
    }

    public void aendereMenge(int index, int menge) {
        zeilen.set(index, zeilen.get(index).mitMenge(menge));
        geaendert = true;
    }

    public void entferne(int index) {
        zeilen.remove(index);
        geaendert = true;
    }

    /** Meldet eine Änderung am Kopf des Belegs (Kunde, Datum). */
    public void merkeAenderung() {
        geaendert = true;
    }

    /** Ob beim Schließen Eingaben verloren gingen (D-F-02). */
    public boolean hatUngespeicherteEingaben() {
        return geaendert;
    }

    /** Erstellt den Beleg oder speichert den geänderten Entwurf und liefert die Meldung dazu. */
    public Meldung speichere(Belegtyp typ, String kundenNr, LocalDate datum) {
        List<Positionsangabe> angaben = zeilen.stream()
                .map(z -> new Positionsangabe(z.produktnummer(), z.menge(), z.bestehend()))
                .toList();
        try {
            Dokument beleg = istBearbeitung()
                    ? dokumentService.aendere(belegnummer, kundenNr, angaben, datum)
                    : erstelle(typ, kundenNr, angaben, datum);
            geaendert = false;
            return Meldung.erfolg(beleg.belegtyp().anzeigename() + " " + beleg.getBelegnummer()
                    + (istBearbeitung() ? " wurde geändert." : " wurde erstellt."));
        } catch (RuntimeException e) {
            // Validierung mit Feldnamen, übrige Fehler im Klartext (FxMeldung)
            return FxMeldung.zuMeldung(e);
        }
    }

    private Dokument erstelle(Belegtyp typ, String kundenNr, List<Positionsangabe> angaben, LocalDate datum) {
        return switch (typ) {
            case ANGEBOT -> dokumentService.erstelleAngebot(kundenNr, angaben, datum);
            case AUFTRAGSBESTAETIGUNG -> dokumentService.erstelleAuftragsbestaetigung(kundenNr, angaben);
            case LIEFERSCHEIN -> dokumentService.erstelleLieferschein(kundenNr, angaben, datum);
            case RECHNUNG -> throw new IllegalStateException(
                    "Rechnungen entstehen über die geführte Erstellung (D-F-09).");
        };
    }
}
