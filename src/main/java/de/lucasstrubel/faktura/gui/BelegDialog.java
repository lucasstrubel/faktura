package de.lucasstrubel.faktura.gui;

import de.lucasstrubel.faktura.dokumente.Belegtyp;
import de.lucasstrubel.faktura.dokumente.Dokument;
import de.lucasstrubel.faktura.dokumente.DokumentService;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;
import de.lucasstrubel.faktura.kunden.Kunde;
import de.lucasstrubel.faktura.kunden.KundenService;
import de.lucasstrubel.faktura.produkte.Produkt;
import de.lucasstrubel.faktura.produkte.ProduktService;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDate;

/**
 * Dialog zur direkten Erstellung von Angebot, Auftragsbestätigung oder
 * Lieferschein (BA-09 bis BA-11) und zum Ändern eines Entwurfs (D-F-29).
 * Rechnungen werden über die geführte Erstellung (Wizard, D-F-09) angelegt;
 * Folgebelege über die Dokumentliste. Zustand und Speichern liegen in der
 * GUI-freien {@link BelegErfassung}.
 */
public final class BelegDialog extends Stage {

    private final BelegErfassung erfassung;

    private final ComboBox<Belegtyp> typWahl = new ComboBox<>();
    private final ComboBox<Kunde> kundenWahl = new ComboBox<>();
    private final ComboBox<Produkt> produktWahl = new ComboBox<>();
    private final Spinner<Integer> mengeWahl = new Spinner<>(1, 99999, 1);
    private final ListView<String> positionsListe = new ListView<>();
    private final Label datumBeschriftung = new Label("Gültig bis (leer = +30 Tage):");
    private final DatePicker datumFeld = Dialoge.datumsfeld(null);

    /** {@code vorhandener} ist der zu ändernde Entwurf oder {@code null} für einen neuen Beleg. */
    public BelegDialog(Window besitzer, DokumentService dokumentService,
                       KundenService kundenService, ProduktService produktService,
                       Dokument vorhandener) {
        this.erfassung = new BelegErfassung(dokumentService, vorhandener);
        Dialoge.richteEin(this, besitzer, vorhandener == null ? "Neuen Beleg erstellen"
                : vorhandener.belegtyp().anzeigename() + " " + vorhandener.getBelegnummer() + " bearbeiten");

        typWahl.getItems().addAll(Belegtyp.ANGEBOT, Belegtyp.AUFTRAGSBESTAETIGUNG,
                Belegtyp.LIEFERSCHEIN);
        typWahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Belegtyp typ) {
                return typ == null ? "" : typ.anzeigename();
            }

            @Override
            public Belegtyp fromString(String text) {
                return null;
            }
        });
        typWahl.getSelectionModel().selectFirst();
        typWahl.valueProperty().addListener((beobachtbar, alt, neu) -> aktualisiereDatumsfeld());

        kundenWahl.getItems().addAll(kundenService.suche(""));
        kundenWahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Kunde kunde) {
                return kunde == null ? ""
                        : kunde.getName() + " (" + kunde.getKundennummer() + ")";
            }

            @Override
            public Kunde fromString(String text) {
                return null;
            }
        });
        produktWahl.getItems().addAll(produktService.suche(""));
        produktWahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Produkt produkt) {
                return produkt == null ? ""
                        : produkt.getBezeichnung() + " (" + produkt.getProduktnummer() + ")";
            }

            @Override
            public Produkt fromString(String text) {
                return null;
            }
        });

        if (vorhandener != null) {
            uebernimm(vorhandener);
        }
        // Erst nach dem Vorbefüllen anmelden, damit nur Nutzereingaben zählen
        kundenWahl.valueProperty().addListener((beobachtbar, alt, neu) -> erfassung.merkeAenderung());
        datumFeld.valueProperty().addListener((beobachtbar, alt, neu) -> erfassung.merkeAenderung());

        Scene szene = new Scene(baueOberflaeche(), 760, 520);
        Dialoge.uebernimmStil(szene, besitzer);
        setMinWidth(560);
        setMinHeight(460);
        setScene(szene);
        setOnCloseRequest(ereignis -> {
            if (!darfVerwerfen()) {
                ereignis.consume();
            }
        });
    }

    /** Belegt die Maske mit dem Entwurf vor; der Belegtyp steht mit der Nummer fest. */
    private void uebernimm(Dokument vorhandener) {
        typWahl.setValue(vorhandener.belegtyp());
        typWahl.setDisable(true);
        kundenWahl.getItems().stream()
                .filter(kunde -> kunde.getKundennummer().equals(vorhandener.getKundenReferenz()))
                .findFirst()
                .ifPresent(kundenWahl::setValue);
        kundenWahl.setDisable(!erfassung.kundeWaehlbar());
        datumFeld.setValue(erfassung.datumsvorgabe());
        positionsListe.getItems().setAll(erfassung.positionen());
    }

    private BorderPane baueOberflaeche() {
        GridPane kopf = new GridPane();
        kopf.setHgap(8);
        kopf.setVgap(6);
        kopf.add(new Label("Belegtyp: *"), 0, 0);
        kopf.add(typWahl, 1, 0);
        kopf.add(new Label("Kunde: *"), 0, 1);
        kopf.add(kundenWahl, 1, 1);
        kopf.add(datumBeschriftung, 0, 2);
        datumFeld.setTooltip(new Tooltip("Optional — über den Kalender wählbar"));
        kopf.add(datumFeld, 1, 2);
        Label legende = new Label("* Pflichtfeld");
        legende.getStyleClass().add("pflichtfeld-legende");
        kopf.add(legende, 0, 3, 2, 1);

        Button hinzufuegen = new Button("Hinzufügen");
        hinzufuegen.setOnAction(e -> fuegePositionHinzu());
        Button mengeAendern = new Button("Menge ändern");
        mengeAendern.setTooltip(new Tooltip(
                "Übernimmt die Menge in die markierte Position; Preis und Steuersatz bleiben"));
        mengeAendern.setOnAction(e -> aendereMenge());
        Button entfernen = new Button("Entfernen");
        entfernen.setOnAction(e -> entfernePosition());
        for (Button knopf : new Button[]{mengeAendern, entfernen}) {
            knopf.disableProperty().bind(
                    positionsListe.getSelectionModel().selectedItemProperty().isNull());
        }
        for (Region element : new Region[]{hinzufuegen, mengeAendern, entfernen}) {
            element.setMinWidth(Region.USE_PREF_SIZE);
        }
        mengeWahl.setPrefWidth(90);
        mengeWahl.setMinWidth(Region.USE_PREF_SIZE);
        produktWahl.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(produktWahl, Priority.ALWAYS);
        // Die Menge der markierten Position ist der Ausgangspunkt für ihre Änderung
        positionsListe.getSelectionModel().selectedIndexProperty().addListener((beobachtbar, alt, neu) -> {
            if (neu.intValue() >= 0) {
                mengeWahl.getValueFactory().setValue(erfassung.menge(neu.intValue()));
            }
        });
        HBox eingabe = new HBox(8, beschriftung("Produkt:"), produktWahl,
                beschriftung("Menge:"), mengeWahl, hinzufuegen, mengeAendern, entfernen);
        eingabe.setAlignment(Pos.CENTER_LEFT);
        eingabe.setPadding(new Insets(8, 0, 4, 0));
        VBox mitte = new VBox(4, eingabe, positionsListe);
        VBox.setVgrow(positionsListe, Priority.ALWAYS);

        Button abbrechen = new Button("Abbrechen");
        abbrechen.setCancelButton(true);
        abbrechen.setOnAction(e -> {
            if (darfVerwerfen()) {
                close();
            }
        });
        Button speichern = new Button(erfassung.istBearbeitung() ? "Speichern" : "Erstellen");
        speichern.setDefaultButton(true);
        speichern.setOnAction(e -> speichere());
        ButtonBar knoepfe = new ButtonBar();
        ButtonBar.setButtonData(abbrechen, ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonBar.setButtonData(speichern, ButtonBar.ButtonData.OK_DONE);
        knoepfe.getButtons().addAll(abbrechen, speichern);
        knoepfe.setPadding(new Insets(10, 0, 0, 0));

        BorderPane wurzel = new BorderPane();
        wurzel.setPadding(new Insets(12));
        wurzel.setTop(kopf);
        wurzel.setCenter(mitte);
        wurzel.setBottom(knoepfe);
        return wurzel;
    }

    /** Schutz vor Datenverlust: Nachfrage, wenn bereits Positionen erfasst wurden (D-F-02). */
    private boolean darfVerwerfen() {
        return !erfassung.hatUngespeicherteEingaben() || FxMeldung.bestaetige("Eingaben verwerfen",
                "Die Eingaben gehen verloren. Dialog wirklich schließen?");
    }

    /** Beschriftung, die in der Eingabezeile nicht schrumpft. */
    private static Label beschriftung(String text) {
        Label label = new Label(text);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    private void aktualisiereDatumsfeld() {
        Belegtyp typ = typWahl.getValue();
        datumBeschriftung.setText(switch (typ) {
            case ANGEBOT -> "Gültig bis (leer = +30 Tage):";
            case LIEFERSCHEIN -> erfassung.istBearbeitung()
                    ? "Lieferdatum (leer = Belegdatum):" : "Lieferdatum (leer = heute):";
            default -> "Datum (entfällt):";
        });
        datumFeld.setDisable(typ != Belegtyp.ANGEBOT && typ != Belegtyp.LIEFERSCHEIN);
    }

    private void fuegePositionHinzu() {
        Produkt produkt = produktWahl.getValue();
        if (produkt == null) {
            return;
        }
        erfassung.fuegeHinzu(produkt, mengeWahl.getValue());
        positionsListe.getItems().setAll(erfassung.positionen());
    }

    private void aendereMenge() {
        int index = positionsListe.getSelectionModel().getSelectedIndex();
        if (index >= 0) {
            erfassung.aendereMenge(index, mengeWahl.getValue());
            positionsListe.getItems().setAll(erfassung.positionen());
            positionsListe.getSelectionModel().select(index);
        }
    }

    private void entfernePosition() {
        int index = positionsListe.getSelectionModel().getSelectedIndex();
        if (index >= 0) {
            erfassung.entferne(index);
            positionsListe.getItems().setAll(erfassung.positionen());
        }
    }

    private void speichere() {
        Kunde kunde = kundenWahl.getValue();
        Belegtyp typ = typWahl.getValue();
        LocalDate datum;
        try {
            // Getippten Text mit übernehmen; unlesbarer Text wird gemeldet
            datum = Dialoge.datum(datumFeld, typ == Belegtyp.LIEFERSCHEIN ? "Lieferdatum" : "Gültig bis");
        } catch (ValidierungsException e) {
            FxMeldung.zeige(FxMeldung.zuMeldung(e), null);
            return;
        }
        Meldung meldung = erfassung.speichere(typ, kunde == null ? null : kunde.getKundennummer(), datum);
        FxMeldung.zeige(meldung, null);
        if (meldung.typ() == MeldungsTyp.ERFOLG) {
            close();
        }
    }
}
