package de.lucasstrubel.faktura.gui;

import de.lucasstrubel.faktura.dokumente.BelegAusgabe;
import de.lucasstrubel.faktura.dokumente.Dokument;
import de.lucasstrubel.faktura.dokumente.DokumentCsvExport;
import de.lucasstrubel.faktura.dokumente.DokumentService;
import de.lucasstrubel.faktura.dokumente.DokumentStatus;
import de.lucasstrubel.faktura.dokumente.Dokumentposition;
import de.lucasstrubel.faktura.dokumente.ERechnungExport;
import de.lucasstrubel.faktura.dokumente.Rechnung;
import de.lucasstrubel.faktura.dokumente.Steuerzeile;
import de.lucasstrubel.faktura.gemeinsam.DatenBereich;
import de.lucasstrubel.faktura.gemeinsam.EreignisBus;
import de.lucasstrubel.faktura.kunden.KundenService;
import de.lucasstrubel.faktura.produkte.ProduktService;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Modulansicht Belege (D-F-06 bis F-08, F-14, F-15) als Master-Detail:
 * gefilterte Belegliste links, Einzelheiten des gewählten Belegs rechts.
 * Statuswechsel liegen in der Werkzeugleiste, die vier Ausgabewege (PDF,
 * E-Rechnung, Druck, Mail) in einem Menü — zuvor standen alle sieben Aktionen
 * gleichrangig nebeneinander.
 *
 * <p>Die Aktionsfreigabe je Status liefert unverändert der GUI-freie
 * {@link DokumentListenController}; die Ausgabe selbst übernimmt
 * {@link BelegAusgabe}, ausgeführt über {@link HintergrundAufgaben}.
 */
public class DokumentAnsichtController {

    /** Schlüssel des Statusfilters für „kein Filter“ (F-06). */
    private static final String ALLE = "ALLE";

    private final DokumentService dokumentService;
    private final KundenService kundenService;
    private final ProduktService produktService;
    private final DokumentCsvExport datenExport;
    private final ERechnungExport eRechnungExport;
    private final BelegAusgabe belegAusgabe;
    private final HintergrundAufgaben hintergrund;
    private final EreignisBus ereignisBus;
    private final DokumentListenController controller;

    @FXML private ComboBox<String> statusFilter;
    @FXML private TextField suchfeld;
    @FXML private SplitPane aufteilung;
    @FXML private TableView<Dokument> tabelle;
    @FXML private TableColumn<Dokument, String> nummerSpalte;
    @FXML private TableColumn<Dokument, LocalDate> datumSpalte;
    @FXML private TableColumn<Dokument, String> kundeSpalte;
    @FXML private TableColumn<Dokument, BigDecimal> bruttoSpalte;
    @FXML private TableColumn<Dokument, String> statusSpalte;
    @FXML private Label trefferAnzeige;
    @FXML private VBox detailBereich;
    @FXML private Button bearbeitenKnopf;
    @FXML private Button folgebelegKnopf;
    @FXML private Button versendenKnopf;
    @FXML private Button stornierenKnopf;
    @FXML private Button bezahltKnopf;
    @FXML private Button zahlungZurueckKnopf;
    @FXML private MenuButton ausgabeMenue;
    @FXML private MenuItem pdfEintrag;
    @FXML private MenuItem eRechnungEintrag;
    @FXML private MenuItem druckenEintrag;
    @FXML private MenuItem mailEintrag;

    public DokumentAnsichtController(DokumentService dokumentService,
                                     KundenService kundenService,
                                     ProduktService produktService,
                                     DokumentCsvExport datenExport,
                                     ERechnungExport eRechnungExport,
                                     BelegAusgabe belegAusgabe,
                                     HintergrundAufgaben hintergrund,
                                     EreignisBus ereignisBus) {
        this.dokumentService = dokumentService;
        this.kundenService = kundenService;
        this.produktService = produktService;
        this.datenExport = datenExport;
        this.eRechnungExport = eRechnungExport;
        this.belegAusgabe = belegAusgabe;
        this.hintergrund = hintergrund;
        this.ereignisBus = ereignisBus;
        this.controller = new DokumentListenController(dokumentService);
    }

    @FXML
    private void initialize() {
        richteFilterEin();
        richteTabelleEin();
        richteKontextmenueEin();

        tabelle.getSelectionModel().selectedItemProperty()
                .addListener((beobachtbar, alt, neu) -> {
                    aktualisiereAktionen();
                    zeigeEinzelheiten(neu);
                });

        aktualisiere();
        ereignisBus.abonniere(DatenBereich.DOKUMENTE, this::aktualisiere);
        // Kundenname und -nummer werden in der Belegliste angezeigt
        ereignisBus.abonniere(DatenBereich.KUNDEN, this::aktualisiere);

        Tastenkuerzel.binde(tabelle, this::oeffneWizard,
                () -> suchfeld.requestFocus(), this::aktualisiere);
    }

    /**
     * Statusfilter mit lesbaren Namen (D-F-06). Gefiltert wird nach dem
     * Anzeigestatus: Eine bezahlte Rechnung erscheint unter „Bezahlt“, nicht
     * zusätzlich unter „Versendet“ — so passt der Filter zum Abzeichen.
     */
    private void richteFilterEin() {
        statusFilter.getItems().add(ALLE);
        for (DokumentStatus status : DokumentStatus.values()) {
            statusFilter.getItems().add(status.name());
        }
        statusFilter.getItems().add(Bausteine.BEZAHLT);
        statusFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(String schluessel) {
                return schluessel == null || ALLE.equals(schluessel)
                        ? "Alle" : Bausteine.statusText(schluessel);
            }

            @Override
            public String fromString(String text) {
                return text;
            }
        });
        statusFilter.getSelectionModel().selectFirst();
        statusFilter.valueProperty().addListener((beobachtbar, alt, neu) -> aktualisiere());
        suchfeld.textProperty().addListener((beobachtbar, alt, neu) -> aktualisiere());
    }

    private void richteTabelleEin() {
        nummerSpalte.setCellValueFactory(z -> new ReadOnlyStringWrapper(z.getValue().getBelegnummer()));
        datumSpalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().getDatum()));
        datumSpalte.setCellFactory(Bausteine.formatierteZelle(TabellenFormat::datum));
        kundeSpalte.setCellValueFactory(z -> new ReadOnlyStringWrapper(z.getValue().getKundeName()));
        bruttoSpalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().getSummeBrutto()));
        bruttoSpalte.setCellFactory(Bausteine.formatierteZelle(TabellenFormat::betrag));
        statusSpalte.setCellValueFactory(z -> new ReadOnlyStringWrapper(
                Bausteine.anzeigestatus(z.getValue())));
        statusSpalte.setCellFactory(Bausteine.statusZelle());
        Bausteine.alsNummernspalte(nummerSpalte);
        Bausteine.alsBetragsspalte(bruttoSpalte);
        Bausteine.passeSpaltenAn(tabelle);

        tabelle.setPlaceholder(Bausteine.leerzustand(Feather.FILE_TEXT,
                "Keine Belege",
                "Mit „Neue Rechnung“ starten Sie die geführte Erstellung."));
    }

    /**
     * Dieselben Aktionen wie in der Werkzeugleiste auch per Rechtsklick — mit
     * denselben Freigaberegeln je Status. Früher war jeder Eintrag aktiv,
     * sobald ein Beleg gewählt war, und erst die Fachlogik lehnte nach einer
     * Rückfrage ab („Angebot AN-… wirklich stornieren?“).
     */
    private void richteKontextmenueEin() {
        MenuItem bearbeiten = new MenuItem("Bearbeiten…");
        bearbeiten.setOnAction(e -> bearbeite());
        MenuItem folgebeleg = new MenuItem("Folgebeleg erzeugen");
        folgebeleg.setOnAction(e -> erzeugeFolgebeleg());
        MenuItem versenden = new MenuItem("Versenden");
        versenden.setOnAction(e -> versende());
        MenuItem bezahlt = new MenuItem("Als bezahlt markieren…");
        bezahlt.setOnAction(e -> markiereBezahlt());
        MenuItem zahlungZurueck = new MenuItem("Zahlungseingang zurücknehmen…");
        zahlungZurueck.setOnAction(e -> nimmZahlungZurueck());
        MenuItem stornieren = new MenuItem("Stornieren");
        stornieren.setOnAction(e -> storniere());
        MenuItem pdf = new MenuItem("Als PDF speichern…");
        pdf.setOnAction(e -> exportierePdf());

        ContextMenu menue = new ContextMenu(bearbeiten, folgebeleg, versenden, bezahlt, zahlungZurueck,
                stornieren, new SeparatorMenuItem(), pdf);
        tabelle.setContextMenu(menue);
        menue.setOnShowing(e -> {
            Dokument dokument = auswahl();
            if (dokument == null) {
                menue.getItems().forEach(eintrag -> eintrag.setDisable(true));
                return;
            }
            BelegAktionen verfuegbar = controller.aktionenFuer(dokument);
            bearbeiten.setDisable(!verfuegbar.bearbeitbar());
            folgebeleg.setDisable(!verfuegbar.folgebelegErzeugbar());
            versenden.setDisable(!verfuegbar.aenderbar());
            bezahlt.setDisable(!verfuegbar.bezahltMarkierbar());
            zahlungZurueck.setDisable(!verfuegbar.zahlungRuecknehmbar());
            stornieren.setDisable(!verfuegbar.stornierbar());
            pdf.setDisable(!verfuegbar.pdfExport());
        });
    }

    private Dokument auswahl() {
        return tabelle.getSelectionModel().getSelectedItem();
    }

    private void aktualisiere() {
        Dokument vorherAusgewaehlt = auswahl();
        String filter = statusFilter.getValue();
        String suchbegriff = suchfeld.getText() == null ? "" : suchfeld.getText().strip();

        List<Dokument> liste = controller.gefiltert(null, suchbegriff).stream()
                .filter(d -> filter == null || ALLE.equals(filter)
                        || filter.equals(Bausteine.anzeigestatus(d)))
                // Jüngste Belege zuerst — nach ihnen wird am häufigsten gesucht
                .sorted(Comparator.comparing(Dokument::getDatum,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Dokument::getBelegnummer, Comparator.reverseOrder()))
                .toList();
        tabelle.getItems().setAll(liste);
        int gesamt = controller.gefiltert(null, null).size();

        if (gesamt == 0) {
            trefferAnzeige.setText("Noch keine Belege vorhanden");
        } else if (liste.isEmpty()) {
            trefferAnzeige.setText("Kein Beleg passt zur Auswahl");
        } else if (liste.size() == gesamt) {
            trefferAnzeige.setText(gesamt + " Belege");
        } else {
            trefferAnzeige.setText(liste.size() + " von " + gesamt + " Belegen");
        }

        // Auswahl über eine Aktualisierung hinweg halten (die Objekte sind neu geladen)
        stelleAuswahlWiederHer(vorherAusgewaehlt);
        aktualisiereAktionen();
        zeigeEinzelheiten(auswahl());
    }

    private void stelleAuswahlWiederHer(Dokument vorher) {
        if (vorher == null) {
            return;
        }
        tabelle.getItems().stream()
                .filter(d -> d.getBelegnummer().equals(vorher.getBelegnummer()))
                .findFirst()
                .ifPresent(d -> tabelle.getSelectionModel().select(d));
    }

    /** Aktiviert/deaktiviert die Belegaktionen gemäß Status (F-08, F-14). */
    private void aktualisiereAktionen() {
        Dokument dokument = auswahl();
        // Das Menü bleibt immer offen: „Alle Belege als CSV…“ braucht keine
        // Auswahl. Gesperrt werden nur die beleggebundenen Einträge.
        zeigeZahlungsaktion(false);
        if (dokument == null) {
            bearbeitenKnopf.setDisable(true);
            folgebelegKnopf.setDisable(true);
            versendenKnopf.setDisable(true);
            stornierenKnopf.setDisable(true);
            bezahltKnopf.setDisable(true);
            pdfEintrag.setDisable(true);
            eRechnungEintrag.setDisable(true);
            druckenEintrag.setDisable(true);
            mailEintrag.setDisable(true);
            return;
        }
        BelegAktionen verfuegbar = controller.aktionenFuer(dokument);
        bearbeitenKnopf.setDisable(!verfuegbar.bearbeitbar());
        folgebelegKnopf.setDisable(!verfuegbar.folgebelegErzeugbar());
        versendenKnopf.setDisable(!verfuegbar.aenderbar());
        stornierenKnopf.setDisable(!verfuegbar.stornierbar());
        bezahltKnopf.setDisable(!verfuegbar.bezahltMarkierbar());
        zeigeZahlungsaktion(verfuegbar.zahlungRuecknehmbar());

        pdfEintrag.setDisable(!verfuegbar.pdfExport());
        druckenEintrag.setDisable(!verfuegbar.pdfExport());
        mailEintrag.setDisable(!verfuegbar.pdfExport());
        // E-Rechnung nur für offene oder versendete Rechnungen (EN 16931)
        eRechnungEintrag.setDisable(!(dokument instanceof Rechnung
                && (dokument.getStatus() == DokumentStatus.OFFEN
                        || dokument.getStatus() == DokumentStatus.VERSENDET)));
    }

    /**
     * „Bezahlt“ und „Zahlung zurücknehmen“ teilen sich einen Platz in der
     * Werkzeugleiste: Je Rechnung ist höchstens eine der beiden Aktionen möglich.
     */
    private void zeigeZahlungsaktion(boolean ruecknahme) {
        bezahltKnopf.setVisible(!ruecknahme);
        bezahltKnopf.setManaged(!ruecknahme);
        zahlungZurueckKnopf.setVisible(ruecknahme);
        zahlungZurueckKnopf.setManaged(ruecknahme);
    }

    /** Baut den Detailbereich zum gewählten Beleg auf (D-F-19). */
    private void zeigeEinzelheiten(Dokument dokument) {
        detailBereich.getChildren().clear();
        if (dokument == null) {
            detailBereich.getChildren().add(Bausteine.leerzustand(Feather.INFO,
                    "Kein Beleg gewählt",
                    "Wählen Sie links einen Beleg, um seine Einzelheiten zu sehen."));
            return;
        }

        Rechnung rechnung = dokument instanceof Rechnung r ? r : null;
        Label titel = new Label(Bausteine.belegart(dokument) + " " + dokument.getBelegnummer());
        titel.getStyleClass().add("detail-titel");
        titel.setWrapText(true);

        String anzeigestatus = Bausteine.anzeigestatus(dokument);
        Label status = new Label(Bausteine.statusText(anzeigestatus));
        status.getStyleClass().addAll("status-abzeichen", "status-" + anzeigestatus);

        detailBereich.getChildren().addAll(titel, status,
                zeile("Datum", TabellenFormat.datum(dokument.getDatum())),
                zeile("Kunde", dokument.getKundeName()),
                zeile("Anschrift", dokument.getKundeAnschrift()));

        if (rechnung != null && rechnung.istStornorechnung()) {
            detailBereich.getChildren().add(zeile("Storniert", rechnung.getStornoZu()));
        } else if (dokument.getVorgaengerNr() != null) {
            detailBereich.getChildren().add(zeile("Vorgänger", dokument.getVorgaengerNr()));
        }
        if (rechnung != null) {
            detailBereich.getChildren().add(
                    zeile("Leistungsdatum", TabellenFormat.datum(rechnung.getLeistungsdatum())));
            if (rechnung.getZahlungsziel() != null) {
                detailBereich.getChildren().add(
                        zeile("Zahlungsziel", TabellenFormat.datum(rechnung.getZahlungsziel())));
            }
            if (rechnung.istBezahlt()) {
                detailBereich.getChildren().add(
                        zeile("Bezahlt am", TabellenFormat.datum(rechnung.getBezahltAm())));
            }
        }
        if (dokument.getStorniertAm() != null) {
            detailBereich.getChildren().add(
                    zeile("Storniert am", TabellenFormat.datum(dokument.getStorniertAm())));
        }

        Label positionenTitel = new Label("Positionen");
        positionenTitel.getStyleClass().add("detail-beschriftung");
        detailBereich.getChildren().add(positionenTitel);
        for (Dokumentposition position : dokument.getPositionen()) {
            detailBereich.getChildren().add(positionszeile(
                    position.getMenge() + " × " + position.getBezeichnung(),
                    TabellenFormat.betrag(position.getPositionssummeNetto())));
        }

        detailBereich.getChildren().add(
                zeile("Netto", TabellenFormat.betrag(dokument.getSummeNetto())));
        // Umsatzsteuer je Steuersatz, wie auf dem Beleg (A-F-25)
        for (Steuerzeile steuer : dokument.steueraufschluesselung()) {
            detailBereich.getChildren().add(zeile("USt " + prozent(steuer.steuersatz()) + " %",
                    TabellenFormat.betrag(steuer.steuer())));
        }
        detailBereich.getChildren().add(
                summenzeile("Brutto", TabellenFormat.betrag(dokument.getSummeBrutto())));
        // Ein Beleg trägt nur einen Grund für 0 %, deshalb genügt der erste Hinweis (A-F-37)
        dokument.getPositionen().stream()
                .map(Dokumentposition::getSteuerhinweis)
                .filter(Objects::nonNull)
                .findFirst()
                .ifPresent(hinweis -> detailBereich.getChildren().add(zeile("Steuerhinweis", hinweis)));
    }

    /**
     * Beschriftung links, Wert rechts. Die Beschriftung darf nie schrumpfen
     * (sonst steht dort „K…“ statt „Kunde“); umbrochen wird ausschließlich der
     * Wert, der den restlichen Platz bekommt.
     */
    private static HBox zeile(String beschriftung, String wert) {
        Label links = new Label(beschriftung);
        links.getStyleClass().add("detail-beschriftung");
        links.setMinWidth(Region.USE_PREF_SIZE);

        Label rechts = new Label(wert == null || wert.isBlank() ? "—" : wert);
        rechts.getStyleClass().add("detail-wert");
        rechts.setWrapText(true);
        // Ohne Mindesthöhe kürzt JavaFX mit „…“, statt umzubrechen
        rechts.setMinHeight(Region.USE_PREF_SIZE);
        rechts.setMaxWidth(Double.MAX_VALUE);
        rechts.setAlignment(Pos.TOP_RIGHT);
        rechts.setTextAlignment(TextAlignment.RIGHT);
        HBox.setHgrow(rechts, Priority.ALWAYS);

        HBox zeile = new HBox(10, links, rechts);
        zeile.setAlignment(Pos.TOP_LEFT);
        return zeile;
    }

    /**
     * Positionszeile: Hier ist die Bezeichnung lang und der Betrag kurz —
     * also genau umgekehrt. Umbrochen wird die Bezeichnung, der Betrag bleibt
     * in einem Stück.
     */
    private static HBox positionszeile(String bezeichnung, String betrag) {
        Label links = new Label(bezeichnung);
        links.getStyleClass().add("detail-beschriftung");
        links.setWrapText(true);
        links.setMinHeight(Region.USE_PREF_SIZE);
        links.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(links, Priority.ALWAYS);

        Label rechts = new Label(betrag);
        rechts.getStyleClass().add("detail-wert");
        rechts.setMinWidth(Region.USE_PREF_SIZE);

        HBox zeile = new HBox(10, links, rechts);
        zeile.setAlignment(Pos.TOP_LEFT);
        return zeile;
    }

    private static String prozent(BigDecimal steuersatz) {
        return steuersatz.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString();
    }

    private static HBox summenzeile(String beschriftung, String wert) {
        HBox zeile = zeile(beschriftung, wert);
        zeile.getChildren().forEach(knoten -> knoten.getStyleClass().add("detail-summe"));
        return zeile;
    }

    @FXML
    private void oeffneWizard() {
        RechnungsWizardController wizardController =
                new RechnungsWizardController(dokumentService, kundenService, produktService);
        new RechnungsWizardDialog(fenster(), wizardController, kundenService, produktService)
                .showAndWait();
    }

    @FXML
    private void oeffneBelegDialog() {
        new BelegDialog(fenster(), dokumentService, kundenService, produktService, null).showAndWait();
    }

    /** Entwurf eines Angebots, einer Auftragsbestätigung oder eines Lieferscheins ändern (A-F-35, D-F-29). */
    @FXML
    private void bearbeite() {
        Dokument dokument = auswahl();
        if (dokument != null) {
            new BelegDialog(fenster(), dokumentService, kundenService, produktService, dokument).showAndWait();
        }
    }

    /** Folgebeleg erzeugen; ein weiterer nur nach Rückfrage (A-F-34, D-F-26). */
    @FXML
    private void erzeugeFolgebeleg() {
        Dokument dokument = auswahl();
        if (dokument == null) {
            return;
        }
        String rueckfrage = controller.rueckfrageFolgebeleg(dokument);
        if (rueckfrage != null && !FxMeldung.bestaetige("Weiterer Folgebeleg", rueckfrage)) {
            return;
        }
        FxMeldung.zeige(controller.erzeugeFolgebeleg(dokument, rueckfrage != null), null);
    }

    @FXML
    private void versende() {
        Dokument dokument = auswahl();
        if (dokument == null || !FxMeldung.bestaetige("Versenden",
                "Beleg " + dokument.getBelegnummer() + " als versendet markieren?\n"
                        + "Danach sind keine inhaltlichen Änderungen mehr möglich (GR-02).")) {
            return;
        }
        FxMeldung.mitFehlerbehandlung(null, () -> {
            dokumentService.versende(dokument.getBelegnummer());
            FxMeldung.zeige(Meldung.erfolg("Der Beleg " + dokument.getBelegnummer()
                    + " ist jetzt im Status VERSENDET."), null);
        });
    }

    /**
     * Stornierung mit Bestätigungsdialog: Rechnungsnummer und Bruttosumme
     * (F-15). Bei einer offenen Rechnung entscheidet die Antwort, ob der Kunde
     * sie schon hat und deshalb eine Stornorechnung entsteht (D-F-27). Die
     * Vorstufen der Rechnung werden nur gekennzeichnet (A-F-36, D-F-30).
     */
    @FXML
    private void storniere() {
        Dokument dokument = auswahl();
        if (dokument == null) {
            return;
        }
        if (!(dokument instanceof Rechnung)) {
            boolean bestaetigt = FxMeldung.bestaetige(dokument.belegtyp().anzeigename() + " stornieren",
                    DokumentListenController.rueckfrageRueckzug(dokument));
            FxMeldung.zeige(controller.zieheZurueck(dokument, bestaetigt), null);
            return;
        }
        String frage = DokumentListenController.rueckfrageStornierung(dokument);
        if (dokument.getStatus() == DokumentStatus.VERSENDET) {
            boolean bestaetigt = FxMeldung.bestaetige("Rechnung stornieren", frage);
            FxMeldung.zeige(controller.storniere(dokument.getBelegnummer(), bestaetigt, true), null);
            return;
        }
        FxMeldung.frageAlternative("Rechnung stornieren", frage,
                        "Ja, mit Stornorechnung", "Nein, nur stornieren")
                .ifPresent(beimKunden -> FxMeldung.zeige(
                        controller.storniere(dokument.getBelegnummer(), true, beimKunden), null));
    }

    /** Zahlungseingang erfassen; das Datum ist mit heute vorbelegt (A-F-28). */
    @FXML
    private void markiereBezahlt() {
        Dokument dokument = auswahl();
        if (!(dokument instanceof Rechnung)) {
            return;
        }
        Dialoge.frageDatum(fenster(), "Zahlungseingang erfassen",
                        "Rechnung " + dokument.getBelegnummer() + " über "
                                + TabellenFormat.betrag(dokument.getSummeBrutto())
                                + " als bezahlt markieren.",
                        "Bezahlt am", LocalDate.now())
                .ifPresent(datum -> FxMeldung.zeige(
                        controller.markiereBezahlt(dokument.getBelegnummer(), datum), null));
    }

    /** Irrtümlich erfassten Zahlungseingang nach Bestätigung zurücknehmen (A-F-28, D-F-28). */
    @FXML
    private void nimmZahlungZurueck() {
        if (!(auswahl() instanceof Rechnung rechnung)) {
            return;
        }
        boolean bestaetigt = FxMeldung.bestaetige("Zahlungseingang zurücknehmen",
                "Den Zahlungseingang vom " + TabellenFormat.datum(rechnung.getBezahltAm())
                        + " für Rechnung " + rechnung.getBelegnummer() + " zurücknehmen?\n"
                        + "Die Rechnung gilt danach wieder als offen.");
        FxMeldung.zeige(controller.nimmZahlungZurueck(rechnung.getBelegnummer(), bestaetigt), null);
    }

    @FXML
    private void exportierePdf() {
        Dokument dokument = auswahl();
        if (dokument == null) {
            return;
        }
        File ziel = zielDatei(dokument.getBelegnummer() + ".pdf");
        if (ziel != null) {
            hintergrund.starte("PDF wird exportiert…", ausgabeMenue,
                    () -> belegAusgabe.exportierePdf(dokument.getBelegnummer(), ziel.toPath()),
                    () -> FxMeldung.zeige(
                            Meldung.erfolg("Das PDF wurde exportiert nach " + ziel), null));
        }
    }

    /** Strukturierte E-Rechnung nach EN 16931 als CII-XML (A-F-30). */
    @FXML
    private void exportiereERechnung() {
        Dokument dokument = auswahl();
        if (!(dokument instanceof Rechnung rechnung)) {
            return;
        }
        File ziel = zielDatei(rechnung.getBelegnummer() + "-erechnung.xml");
        if (ziel != null) {
            hintergrund.starte("E-Rechnung wird erzeugt…", ausgabeMenue,
                    () -> eRechnungExport.exportiereXml(rechnung, ziel.toPath()),
                    () -> FxMeldung.zeige(Meldung.erfolg(
                            "Die E-Rechnung (EN 16931) wurde exportiert nach " + ziel), null));
        }
    }

    /** Vollständiger Datenexport aller Belege als CSV (Q-08, IF-04). */
    @FXML
    private void exportiereDaten() {
        File ziel = zielDatei("dokumente.csv");
        if (ziel != null) {
            hintergrund.starte("Belegdaten werden exportiert…", null,
                    () -> datenExport.exportiereCsv(ziel.toPath()),
                    () -> FxMeldung.zeige(Meldung.erfolg(
                            "Die Belegdaten wurden exportiert nach " + ziel), null));
        }
    }

    /** Optionaler Druck über das Betriebssystem (IF-02). */
    @FXML
    private void drucke() {
        Dokument dokument = auswahl();
        if (dokument == null) {
            return;
        }
        hintergrund.starte("Beleg wird gedruckt…", ausgabeMenue,
                () -> belegAusgabe.drucke(dokument.getBelegnummer()), null);
    }

    /** Optionaler Versand über den Standard-E-Mail-Client (IF-03). */
    @FXML
    private void sendePerMail() {
        Dokument dokument = auswahl();
        if (dokument == null) {
            return;
        }
        hintergrund.starte("Mailprogramm wird geöffnet…", ausgabeMenue,
                () -> belegAusgabe.sendePerMail(dokument.getBelegnummer()), null);
    }

    /** Speicherdialog mit vorbelegtem Dateinamen; {@code null}, wenn abgebrochen. */
    private File zielDatei(String vorschlag) {
        FileChooser auswahlDialog = new FileChooser();
        auswahlDialog.setInitialFileName(vorschlag);
        return auswahlDialog.showSaveDialog(fenster());
    }

    private javafx.stage.Window fenster() {
        return tabelle.getScene().getWindow();
    }
}
