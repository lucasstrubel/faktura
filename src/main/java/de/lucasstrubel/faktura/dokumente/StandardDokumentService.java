package de.lucasstrubel.faktura.dokumente;

import de.lucasstrubel.faktura.firma.Firmenprofil;
import de.lucasstrubel.faktura.firma.FirmenprofilService;
import de.lucasstrubel.faktura.gemeinsam.DatenBereich;
import de.lucasstrubel.faktura.gemeinsam.DatenGeaendertEreignis;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import de.lucasstrubel.faktura.kunden.Kunde;
import de.lucasstrubel.faktura.kunden.KundenService;
import de.lucasstrubel.faktura.produkte.Einheiten;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;
import de.lucasstrubel.faktura.produkte.Produkt;
import de.lucasstrubel.faktura.produkte.ProduktService;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Standardimplementierung des {@link DokumentService} (Komponente A, Kapitel 7):
 * orchestriert {@link BelegnummernGenerator}, {@link KundenService},
 * {@link ProduktService}, {@link FirmenprofilService},
 * {@link DokumentRepository} und {@link PdfExporter}.
 */
@Service
public class StandardDokumentService implements DokumentService {

    private static final Logger LOG = LoggerFactory.getLogger(StandardDokumentService.class);

    /** Standard-Zahlungsziel in Kalendertagen ab Rechnungsdatum (GR-06, F-14). */
    public static final int STANDARD_ZAHLUNGSZIEL_TAGE = 14;

    /** Standard-Gültigkeit eines Angebots in Kalendertagen ab Erstelldatum (F-02). */
    public static final int STANDARD_GUELTIGKEIT_TAGE = 30;

    /** Protokollierter Benutzer einer Stornierung (BA-14); Einzelplatzbetrieb. */
    public static final String SYSTEM_BENUTZER = "Anwender";

    private final DokumentRepository repository;
    private final BelegnummernGenerator nummernGenerator;
    private final KundenService kundenService;
    private final ProduktService produktService;
    private final FirmenprofilService firmenprofilService;
    private final PdfExporter pdfExporter;
    private final ApplicationEventPublisher ereignisse;

    public StandardDokumentService(DokumentRepository repository,
                                   BelegnummernGenerator nummernGenerator,
                                   KundenService kundenService,
                                   ProduktService produktService,
                                   FirmenprofilService firmenprofilService,
                                   PdfExporter pdfExporter,
                                   ApplicationEventPublisher ereignisse) {
        this.repository = repository;
        this.nummernGenerator = nummernGenerator;
        this.kundenService = kundenService;
        this.produktService = produktService;
        this.firmenprofilService = firmenprofilService;
        this.pdfExporter = pdfExporter;
        this.ereignisse = ereignisse;
    }

    @Override
    @Transactional
    public Angebot erstelleAngebot(String kundenNr, List<Positionsangabe> positionen, LocalDate gueltigBis) {
        LocalDate datum = LocalDate.now();
        pruefeGueltigBis(gueltigBis, datum);
        Angebot angebot = new Angebot();
        return erstelleBeleg(angebot, kundenNr, positionen, datum, () ->
                angebot.setGueltigBis(gueltigBis != null
                        ? gueltigBis
                        : datum.plusDays(STANDARD_GUELTIGKEIT_TAGE)));
    }

    @Override
    @Transactional
    public Auftragsbestaetigung erstelleAuftragsbestaetigung(String kundenNr, List<Positionsangabe> positionen) {
        return erstelleBeleg(new Auftragsbestaetigung(), kundenNr, positionen,
                LocalDate.now(), () -> { });
    }

    @Override
    @Transactional
    public Lieferschein erstelleLieferschein(String kundenNr, List<Positionsangabe> positionen, LocalDate lieferdatum) {
        LocalDate datum = LocalDate.now();
        Lieferschein lieferschein = new Lieferschein();
        return erstelleBeleg(lieferschein, kundenNr, positionen, datum, () ->
                lieferschein.setLieferdatum(lieferdatum != null ? lieferdatum : datum));
    }

    @Override
    @Transactional
    public Rechnung erstelleRechnung(String kundenNr, List<Positionsangabe> positionen,
                                     LocalDate rechnungsdatum, LocalDate leistungsdatum,
                                     LocalDate zahlungsziel) {
        if (rechnungsdatum == null) {
            throw new ValidierungsException("Rechnungsdatum",
                    "Das Pflichtfeld 'Rechnungsdatum' fehlt (F-18).");
        }
        if (zahlungsziel != null && zahlungsziel.isBefore(rechnungsdatum)) {
            throw new ValidierungsException("Zahlungsziel",
                    "Das 'Zahlungsziel' darf nicht vor dem Rechnungsdatum liegen (A-F-32).");
        }
        Rechnung rechnung = new Rechnung();
        return erstelleBeleg(rechnung, kundenNr, positionen, rechnungsdatum, () -> {
            rechnung.setLeistungsdatum(leistungsdatum != null ? leistungsdatum : rechnungsdatum);
            rechnung.setZahlungsziel(zahlungsziel != null
                    ? zahlungsziel
                    : rechnungsdatum.plusDays(STANDARD_ZAHLUNGSZIEL_TAGE));
            rechnung.setzeStatus(DokumentStatus.OFFEN);
        });
    }

    /**
     * Überschreibt die Default-Methode der Schnittstelle nur, um sie
     * transaktional zu machen: Ein Default-Methoden-Aufruf liefe am
     * Transaktions-Proxy vorbei — die Nummernvergabe liefe dann in einer
     * eigenen Transaktion, und ein gescheitertes Speichern hinterließe eine
     * Lücke (GR-01, NK-01).
     */
    @Override
    @Transactional
    public Rechnung erstelleRechnung(String kundenNr, List<Positionsangabe> positionen,
                                     LocalDate rechnungsdatum, LocalDate zahlungsziel) {
        return erstelleRechnung(kundenNr, positionen, rechnungsdatum, null, zahlungsziel);
    }

    /**
     * Gemeinsamer Ablauf aller vier Belegarten: erst fachlich prüfen, dann die
     * Belegnummer ziehen, Kopfdaten und Positionen setzen, speichern und die
     * Ansichten benachrichtigen. Die belegtypeigenen Felder (Gültigkeit,
     * Lieferdatum, Zahlungsziel, Status) trägt der Aufrufer über
     * {@code spezifisch} nach.
     *
     * <p>Die Reihenfolge ist bewusst: Kunde, Positionen und Firmenprofil
     * werden geprüft, <em>bevor</em> die Nummer gezogen wird — ein
     * Eingabefehler soll den Nummernkreis gar nicht erst berühren. Scheitert
     * danach das Speichern, rollt die Transaktion die Nummernvergabe zurück
     * (GR-01).
     */
    private <T extends Dokument> T erstelleBeleg(T beleg, String kundenNr,
                                                 List<Positionsangabe> positionen,
                                                 LocalDate datum, Runnable spezifisch) {
        Kunde kunde = pruefeKunde(kundenNr);
        List<Dokumentposition> dokumentpositionen = bauePositionen(positionen);
        Firmenprofil aussteller = firmenprofilService.fuerBeleg(beleg instanceof Rechnung);

        vergebeNummer(beleg, datum);
        beleg.setDatum(datum);
        beleg.setzeKunde(kunde);
        beleg.setzeAussteller(aussteller);
        beleg.setzePositionen(dokumentpositionen);
        spezifisch.run();
        repository.speichere(beleg);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
        return beleg;
    }

    /** Überschrieben statt geerbt, damit der Aufruf über den Transaktions-Proxy läuft (GR-01). */
    @Override
    @Transactional
    public Dokument erzeugeFolgebeleg(String belegnummer) {
        return erzeugeFolgebeleg(belegnummer, false);
    }

    @Override
    @Transactional
    public Dokument erzeugeFolgebeleg(String belegnummer, boolean weitererErlaubt) {
        Dokument vorgaenger = pruefeBeleg(belegnummer);
        if (vorgaenger.getStatus() == DokumentStatus.STORNIERT) {
            throw new IllegalStateException("Aus dem stornierten Beleg " + belegnummer
                    + " entsteht kein Folgebeleg (A-F-36).");
        }
        if (!weitererErlaubt) {
            pruefeOhneFolgebeleg(vorgaenger,
                    "Bitte bestätigen, wenn trotzdem ein weiterer entstehen soll (A-F-34).");
        }
        LocalDate datum = LocalDate.now();

        Dokument folgebeleg = switch (vorgaenger.belegtyp()) {
            case ANGEBOT -> new Auftragsbestaetigung();
            case AUFTRAGSBESTAETIGUNG -> {
                Lieferschein lieferschein = new Lieferschein();
                lieferschein.setLieferdatum(datum);
                yield lieferschein;
            }
            case LIEFERSCHEIN -> {
                // Leistungsdatum ist der Tag der Lieferung, nicht der Tag der
                // Rechnungsstellung (§ 14 Abs. 4 Nr. 6 UStG, A-F-31)
                LocalDate lieferdatum = ((Lieferschein) vorgaenger).getLieferdatum();
                Rechnung rechnung = new Rechnung();
                rechnung.setLeistungsdatum(lieferdatum != null ? lieferdatum : datum);
                rechnung.setZahlungsziel(datum.plusDays(STANDARD_ZAHLUNGSZIEL_TAGE));
                yield rechnung;
            }
            case RECHNUNG -> throw new ValidierungsException("Beleg",
                    "Für eine Rechnung kann kein Folgebeleg erzeugt werden.");
        };
        List<Dokumentposition> positionen = vorgaenger.getPositionen().stream()
                .map(this::ergaenzeNullsteuergrund)
                .toList();
        pruefeNullsteuergruende(positionen);
        Firmenprofil aussteller = firmenprofilService.fuerBeleg(folgebeleg instanceof Rechnung);

        vergebeNummer(folgebeleg, datum);
        folgebeleg.setDatum(datum);
        // Übernahme von Kunde, Positionen und Mengen aus dem Vorgänger (GR-05, F-22)
        folgebeleg.setzeKunde(vorgaenger.getKundenReferenz(),
                vorgaenger.getKundeName(), vorgaenger.getKundeAnschrift());
        folgebeleg.setzeEmpfaenger(Empfaenger.ermittle(vorgaenger,
                kundenService.findeKunde(vorgaenger.getKundenReferenz())));
        folgebeleg.setzeAussteller(aussteller);
        folgebeleg.setzePositionen(positionen);
        folgebeleg.setVorgaengerNr(vorgaenger.getBelegnummer());
        if (folgebeleg instanceof Rechnung rechnung) {
            rechnung.setzeStatus(DokumentStatus.OFFEN);
        }
        repository.speichere(folgebeleg);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
        return folgebeleg;
    }

    @Override
    public List<Dokument> gueltigeFolgebelege(String belegnummer) {
        return repository.folgebelege(belegnummer).stream()
                .filter(d -> d.getStatus() != DokumentStatus.STORNIERT)
                .filter(d -> !(d instanceof Rechnung rechnung && rechnung.istStornorechnung()))
                .toList();
    }

    /** Lehnt ab, solange aus dem Beleg ein gültiger Folgebeleg entstanden ist (A-F-34 bis A-F-36). */
    private void pruefeOhneFolgebeleg(Dokument dokument, String abhilfe) {
        List<Dokument> folgebelege = gueltigeFolgebelege(dokument.getBelegnummer());
        if (!folgebelege.isEmpty()) {
            throw new IllegalStateException("Zu " + dokument.getBelegnummer()
                    + " gibt es bereits einen gültigen Folgebeleg: "
                    + folgebelege.stream()
                            .map(d -> d.belegtyp().anzeigename() + " " + d.getBelegnummer())
                            .collect(Collectors.joining(", "))
                    + ". " + abhilfe);
        }
    }

    /**
     * Ein Entwurf war noch nicht beim Kunden und darf sich ändern. Behaltene
     * Positionen tragen weiter ihren vereinbarten Preis, neue den aktuellen;
     * so verschiebt eine Korrektur der Menge keinen Angebotspreis. Geprüft
     * wird vollständig, bevor sich am Beleg etwas ändert.
     */
    @Override
    @Transactional
    public Dokument aendere(String belegnummer, String kundenNr, List<Positionsangabe> positionen,
                            LocalDate datum) {
        Dokument dokument = pruefeBeleg(belegnummer);
        if (dokument instanceof Rechnung) {
            throw new ValidierungsException("Beleg", "Eine Rechnung wird nicht geändert, sondern "
                    + "storniert und neu erstellt (A-F-35).");
        }
        dokument.pruefeAenderbar();
        pruefeOhneFolgebeleg(dokument,
                "Ändern lässt sich der Beleg erst, wenn dieser storniert ist (A-F-35).");
        Kunde kunde = pruefeKunde(kundenNr);
        if (dokument.getVorgaengerNr() != null && !kundenNr.equals(dokument.getKundenReferenz())) {
            throw new ValidierungsException("Kunde", "Der Kunde stammt aus dem Vorgänger "
                    + dokument.getVorgaengerNr() + " und lässt sich nicht wechseln (GR-05).");
        }
        if (dokument instanceof Angebot) {
            pruefeGueltigBis(datum, dokument.getDatum());
        }
        List<Dokumentposition> neuePositionen = bauePositionen(positionen, dokument.getPositionen());
        Firmenprofil aussteller = firmenprofilService.fuerBeleg(false);

        dokument.setzeKunde(kunde);
        dokument.setzeAussteller(aussteller);
        dokument.setzePositionen(neuePositionen);
        if (dokument instanceof Angebot angebot) {
            angebot.setGueltigBis(datum != null ? datum
                    : angebot.getDatum().plusDays(STANDARD_GUELTIGKEIT_TAGE));
        } else if (dokument instanceof Lieferschein lieferschein) {
            lieferschein.setLieferdatum(datum != null ? datum : lieferschein.getDatum());
        }
        repository.speichere(dokument);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
        return dokument;
    }

    @Override
    @Transactional
    public Dokument zieheZurueck(String belegnummer) {
        Dokument dokument = pruefeBeleg(belegnummer);
        if (dokument instanceof Rechnung) {
            throw new ValidierungsException("Beleg", "Für Rechnungen gilt die Stornierung mit "
                    + "Stornorechnung (A-F-29).");
        }
        pruefeOhneFolgebeleg(dokument, "Bitte zuerst diesen stornieren (A-F-36).");
        dokument.storniere(LocalDate.now(), SYSTEM_BENUTZER);
        repository.speichere(dokument);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
        return dokument;
    }

    @Override
    @Transactional
    public void versende(String belegnummer) {
        Dokument dokument = pruefeBeleg(belegnummer);
        dokument.versende();
        repository.speichere(dokument);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
    }

    /** Überschrieben statt geerbt, damit der Aufruf über den Transaktions-Proxy läuft (GR-01). */
    @Override
    @Transactional
    public Rechnung storniere(String rechnungsnummer) {
        return storniere(rechnungsnummer, false);
    }

    /**
     * Storniert eine Rechnung (F-19, F-20, A-F-29). Eine Rechnung, die den
     * Empfänger nie erreicht hat, wird nur gekennzeichnet. Liegt sie beim
     * Kunden, gleicht sie eine neue Stornorechnung mit negativen Mengen aus,
     * die eine eigene Nummer aus dem lückenlosen Rechnungskreis erhält (F-24).
     * Der Status {@code OFFEN} beweist das nicht: Auch ein exportiertes PDF
     * kann beim Kunden sein, deshalb entscheidet zusätzlich {@code beimKunden}.
     * Kennzeichnung und Stornorechnung entstehen in einer Transaktion.
     */
    @Override
    @Transactional
    public Rechnung storniere(String rechnungsnummer, boolean beimKunden) {
        Dokument dokument = pruefeBeleg(rechnungsnummer);
        if (!(dokument instanceof Rechnung rechnung)) {
            throw new ValidierungsException("Beleg",
                    "Nur Rechnungen können storniert werden (F-19).");
        }
        boolean stornorechnungNoetig = beimKunden || rechnung.getStatus() == DokumentStatus.VERSENDET;
        LocalDate heute = LocalDate.now();
        rechnung.storniere(heute, SYSTEM_BENUTZER);
        repository.speichere(rechnung);

        Rechnung ergebnis = rechnung;
        if (stornorechnungNoetig) {
            ergebnis = erstelleStornorechnung(rechnung, heute);
        }
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
        return ergebnis;
    }

    /**
     * Stornorechnung zu einer Rechnung, die der Kunde hat (A-F-29): gleiche Kunden-,
     * Aussteller- und Leistungsdaten, alle Mengen negiert, ohne Zahlungsziel.
     */
    private Rechnung erstelleStornorechnung(Rechnung original, LocalDate datum) {
        Rechnung storno = new Rechnung();
        vergebeNummer(storno, datum);
        storno.setDatum(datum);
        storno.setzeKunde(original.getKundenReferenz(), original.getKundeName(),
                original.getKundeAnschrift());
        storno.setzeEmpfaenger(original.getEmpfaenger());
        storno.setzeAussteller(original.getAussteller() != null
                ? original.getAussteller()
                : firmenprofilService.fuerBeleg(true));
        storno.setzePositionen(stornopositionen(original).stream()
                .map(Dokumentposition::negiert)
                .toList());
        storno.stelleBetragssnapshotWiederHer(original.getBetragssnapshot().negiert());
        storno.setVorgaengerNr(original.getBelegnummer());
        storno.setStornoZu(original.getBelegnummer());
        storno.setLeistungsdatum(original.getLeistungsdatum());
        storno.setzeStatus(DokumentStatus.OFFEN);
        repository.speichere(storno);
        return storno;
    }

    /**
     * Eine Rechnung vor Version 3.3 nennt keinen Grund für 0 % Umsatzsteuer; ohne
     * ihn gäbe es zur Stornorechnung nie eine E-Rechnung. Er kommt deshalb vom
     * Produkt, sofern er eindeutig ist. Ein fehlender hält das Storno nicht auf (A-F-37).
     */
    private List<Dokumentposition> stornopositionen(Rechnung original) {
        List<Dokumentposition> ergaenzt = original.getPositionen().stream()
                .map(this::ergaenzeNullsteuergrund)
                .toList();
        return hatEinheitlichenSteuerhinweis(ergaenzt) ? ergaenzt : original.getPositionen();
    }

    @Override
    @Transactional
    public void markiereBezahlt(String rechnungsnummer, LocalDate bezahltAm) {
        Dokument dokument = pruefeBeleg(rechnungsnummer);
        if (!(dokument instanceof Rechnung rechnung)) {
            throw new ValidierungsException("Beleg",
                    "Nur Rechnungen können als bezahlt markiert werden (A-F-28).");
        }
        if (bezahltAm == null) {
            throw new ValidierungsException("Zahlungsdatum",
                    "Das Pflichtfeld 'Zahlungsdatum' fehlt (A-F-28).");
        }
        if (rechnung.getDatum() != null && bezahltAm.isBefore(rechnung.getDatum())) {
            throw new ValidierungsException("Zahlungsdatum",
                    "Das 'Zahlungsdatum' darf nicht vor dem Rechnungsdatum liegen (A-F-28).");
        }
        // Nur bei der Eingabe geprüft: Zukünftige Daten aus Beständen vor 3.3 bleiben lesbar
        if (bezahltAm.isAfter(LocalDate.now())) {
            throw new ValidierungsException("Zahlungsdatum",
                    "Das 'Zahlungsdatum' darf nicht in der Zukunft liegen (A-F-28).");
        }
        rechnung.markiereBezahlt(bezahltAm);
        repository.speichere(rechnung);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
    }

    @Override
    @Transactional
    public void nimmZahlungZurueck(String rechnungsnummer) {
        Dokument dokument = pruefeBeleg(rechnungsnummer);
        if (!(dokument instanceof Rechnung rechnung)) {
            throw new ValidierungsException("Beleg",
                    "Nur Rechnungen haben einen Zahlungseingang (A-F-28).");
        }
        LocalDate bisher = rechnung.nimmZahlungZurueck();
        repository.speichere(rechnung);
        LOG.info("Zahlungseingang vom {} für {} zurückgenommen", bisher, rechnungsnummer);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.DOKUMENTE));
    }

    @Override
    public List<Dokument> alleDokumente() {
        return repository.alle();
    }

    @Override
    public List<Rechnung> offeneRechnungen() {
        return repository.alle().stream()
                .filter(d -> d instanceof Rechnung && d.getStatus() == DokumentStatus.OFFEN)
                .map(d -> (Rechnung) d)
                .toList();
    }

    @Override
    public Summen berechneSummen(List<Positionsangabe> positionen) {
        Rechnung probe = new Rechnung();
        probe.setzePositionen(bauePositionen(positionen));
        return new Summen(probe.getSummeNetto(), probe.getSummeSteuer(), probe.getSummeBrutto());
    }

    @Override
    public void exportierePdf(String belegnummer, Path zielDatei) {
        pdfExporter.exportiere(pruefeBeleg(belegnummer), zielDatei);
    }

    /**
     * Zieht die nächste Belegnummer. Liefert der Nummernkreis eine bereits
     * vergebene Nummer, wird abgebrochen, statt einen Bestandsbeleg — womöglich
     * eine versendete Rechnung — stillschweigend zu überschreiben (GR-01, GR-02).
     */
    private void vergebeNummer(Dokument beleg, LocalDate datum) {
        String nummer = nummernGenerator.naechsteNummer(beleg.belegtyp(), datum.getYear());
        if (repository.findeNachNummer(nummer) != null) {
            throw new IllegalStateException("Die Belegnummer " + nummer
                    + " ist bereits vergeben; der Nummernkreis ist inkonsistent.");
        }
        beleg.setBelegnummer(nummer);
    }

    private static void pruefeGueltigBis(LocalDate gueltigBis, LocalDate angebotsdatum) {
        if (gueltigBis != null && gueltigBis.isBefore(angebotsdatum)) {
            throw new ValidierungsException("Gültig bis",
                    "'Gültig bis' darf nicht vor dem Angebotsdatum liegen (A-F-32).");
        }
    }

    private Kunde pruefeKunde(String kundenNr) {
        if (kundenNr == null || kundenNr.isBlank()) {
            throw new ValidierungsException("Kunde",
                    "Das Pflichtfeld 'Kunde' fehlt (F-18).");
        }
        Kunde kunde = kundenService.findeKunde(kundenNr);
        if (kunde == null) {
            throw new ValidierungsException("Kunde",
                    "Der Kunde " + kundenNr + " existiert nicht.");
        }
        return kunde;
    }

    private Dokument pruefeBeleg(String belegnummer) {
        Dokument dokument = repository.findeNachNummer(belegnummer);
        if (dokument == null) {
            throw new ValidierungsException("Beleg",
                    "Der Beleg " + belegnummer + " existiert nicht.");
        }
        return dokument;
    }

    /** Baut die Positionen mit Produkt-Snapshot; mindestens eine Position erforderlich (F-18). */
    private List<Dokumentposition> bauePositionen(List<Positionsangabe> positionen) {
        return bauePositionen(positionen, List.of());
    }

    /** Wie oben; eine Angabe mit {@code bestehendePosition} behält deren Snapshot (A-F-35). */
    private List<Dokumentposition> bauePositionen(List<Positionsangabe> positionen,
                                                  List<Dokumentposition> bestehende) {
        if (positionen == null || positionen.isEmpty()) {
            throw new ValidierungsException("Position",
                    "Mindestens eine 'Position' ist erforderlich (F-18).");
        }
        List<Dokumentposition> ergebnis = new ArrayList<>();
        for (Positionsangabe angabe : positionen) {
            if (angabe.menge() <= 0) {
                throw new ValidierungsException("Menge",
                        "Die 'Menge' muss größer als 0 sein.");
            }
            if (angabe.bestehendePosition() != null) {
                if (angabe.bestehendePosition() < 0 || angabe.bestehendePosition() >= bestehende.size()) {
                    throw new ValidierungsException("Position", "Die Position "
                            + (angabe.bestehendePosition() + 1) + " gibt es auf dem Beleg nicht (A-F-35).");
                }
                ergebnis.add(ergaenzeNullsteuergrund(
                        bestehende.get(angabe.bestehendePosition()).mitMenge(angabe.menge())));
                continue;
            }
            Produkt produkt = produktService.findeProdukt(angabe.produktnummer());
            if (produkt == null) {
                throw new ValidierungsException("Produkt",
                        "Das Produkt " + angabe.produktnummer() + " existiert nicht.");
            }
            // Snapshot von Bezeichnung, Einzelpreis, Steuersatz und Einheit (GR-03, F-23, A-F-33);
            // ohne Produkteinheit gilt "Stück" (C62) wie vor 3.1
            String einheit = Einheiten.fuerBeleg(produkt.getEinheit());
            ergebnis.add(new Dokumentposition(produkt.getProduktnummer(), produkt.getBezeichnung(),
                    angabe.menge(), produkt.getEinzelpreisNetto(), produkt.getSteuersatz(),
                    einheit, Einheiten.code(einheit))
                    .mitNullsteuergrund(produkt.getNullsteuergrund(), steuerhinweis(produkt)));
        }
        pruefeNullsteuergruende(ergebnis);
        return ergebnis;
    }

    private static String steuerhinweis(Produkt produkt) {
        return produkt.getNullsteuergrund() == null ? null
                : produkt.getNullsteuergrund().hinweis(produkt.getSteuerhinweis());
    }

    /**
     * Positionen vor Version 3.3 nennen keinen Grund für 0 % Umsatzsteuer; der
     * neue Beleg übernimmt ihn vom Produkt, sobald er dort hinterlegt ist (A-F-37).
     */
    private Dokumentposition ergaenzeNullsteuergrund(Dokumentposition position) {
        if (!position.istNullbesteuert() || position.getNullsteuergrund() != null) {
            return position;
        }
        Produkt produkt = produktService.findeProdukt(position.getProduktReferenz());
        return produkt == null ? position
                : position.mitNullsteuergrund(produkt.getNullsteuergrund(), steuerhinweis(produkt));
    }

    /**
     * 0 % Umsatzsteuer braucht auf neuen Belegen einen Grund, und zwar einen
     * einheitlichen (A-F-37): Die Steueraufschlüsselung führt je Steuersatz eine
     * Zeile, zu der genau ein Hinweis gehört. Kleinunternehmer dürfen daneben
     * keine Umsatzsteuer ausweisen; sie schuldeten sie sonst (§ 14c UStG).
     */
    private void pruefeNullsteuergruende(List<Dokumentposition> positionen) {
        List<Dokumentposition> nullbesteuert = positionen.stream()
                .filter(Dokumentposition::istNullbesteuert)
                .toList();
        for (Dokumentposition position : nullbesteuert) {
            if (position.getNullsteuergrund() == null) {
                throw new ValidierungsException("Grund für 0 %", "Für '" + position.getBezeichnung()
                        + "' (" + position.getProduktReferenz() + ") mit 0 % Umsatzsteuer fehlt der Grund. "
                        + abhilfeOhneGrund(position));
            }
        }
        if (!hatEinheitlichenSteuerhinweis(nullbesteuert)) {
            throw new ValidierungsException("Grund für 0 %", "Positionen mit 0 % Umsatzsteuer aus "
                    + "verschiedenen Gründen gehören auf getrennte Belege (A-F-37).");
        }
        if (nullbesteuert.size() < positionen.size() && nullbesteuert.stream()
                .anyMatch(p -> p.getNullsteuergrund() == Nullsteuergrund.KLEINUNTERNEHMER)) {
            throw new ValidierungsException("Steuersatz", "Kleinunternehmer (§ 19 UStG) weisen keine "
                    + "Umsatzsteuer aus; der Beleg enthält aber auch besteuerte Positionen (A-F-37).");
        }
    }

    /**
     * Ein inzwischen besteuertes Produkt führt keinen Grund für 0 %. Preis und
     * Steuersatz der Position sind ein Snapshot, deshalb schadet es ihr nicht,
     * das Produkt für den Folgebeleg kurz umzustellen.
     */
    private String abhilfeOhneGrund(Dokumentposition position) {
        Produkt produkt = produktService.findeProdukt(position.getProduktReferenz());
        return produkt == null || produkt.getSteuersatz().signum() == 0
                ? "Bitte am Produkt ergänzen (A-F-37)."
                : "Das Produkt ist inzwischen besteuert: Bitte dort vorübergehend 0 % mit Grund "
                        + "eintragen, den Vorgang wiederholen und den Steuersatz zurückstellen (A-F-37).";
    }

    private static boolean hatEinheitlichenSteuerhinweis(List<Dokumentposition> positionen) {
        return positionen.stream()
                .filter(Dokumentposition::istNullbesteuert)
                .map(Dokumentposition::getSteuerhinweis)
                .distinct()
                .count() <= 1;
    }
}
