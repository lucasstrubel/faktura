package de.lucasstrubel.faktura.gui;

import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;
import de.lucasstrubel.faktura.produkte.Produkt;
import de.lucasstrubel.faktura.produkte.Einheiten;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;
import de.lucasstrubel.faktura.produkte.ProduktVerwaltungsService;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Modale Formular-Maske zum Anlegen und Bearbeiten eines Produkts (D-F-04,
 * F-05): Pflicht- und optionale Felder mit Kennzeichnung, Live-Prüfung des
 * Preisformats (Q-09) und Schutz vor unbeabsichtigtem Verwerfen (D-F-02).
 */
public class ProduktFormularDialog extends Stage {

    private static final String NULLSATZ = "0 %";
    private static final String[] STEUERSAETZE = {"19 %", "7 %", NULLSATZ};

    private final ProduktVerwaltungsService service;
    /** Produktnummer des bearbeiteten Produkts; {@code null} = Neuanlage. */
    private final String vorhandeneNummer;

    private final TextField bezeichnungFeld = new TextField();
    private final TextField beschreibungFeld = new TextField();
    private final TextField preisFeld = new TextField();
    private final ComboBox<String> steuersatzWahl = new ComboBox<>();
    private final ComboBox<String> einheitWahl = new ComboBox<>();
    private final TextField einheitFeld = einheitWahl.getEditor();
    private final ComboBox<Nullsteuergrund> grundWahl = new ComboBox<>();
    private final TextField steuerhinweisFeld = new TextField();
    private final Label liveMeldung = new Label();
    private final Map<String, Control> felder = new LinkedHashMap<>();

    private boolean ungespeichert;

    public ProduktFormularDialog(Window besitzer, ProduktVerwaltungsService service,
                                 Produkt vorhandenes) {
        this.service = service;
        this.vorhandeneNummer = vorhandenes == null ? null : vorhandenes.getProduktnummer();
        Dialoge.richteEin(this, besitzer, vorhandenes == null ? "Neues Produkt anlegen"
                : "Produkt " + vorhandenes.getProduktnummer() + " bearbeiten");

        steuersatzWahl.getItems().addAll(STEUERSAETZE);
        steuersatzWahl.getSelectionModel().selectFirst();
        einheitWahl.setEditable(true);
        einheitWahl.getItems().addAll(Einheiten.VORGABEN);
        einheitWahl.setValue(Einheiten.STANDARD);

        felder.put("Bezeichnung", bezeichnungFeld);
        felder.put("Einzelpreis", preisFeld);
        felder.put("Steuersatz", steuersatzWahl);
        felder.put("Grund für 0 %", grundWahl);
        felder.put("Steuerhinweis", steuerhinweisFeld);
        richteNullsteuergrundEin();

        Scene szene = new Scene(baueOberflaeche());
        Dialoge.uebernimmStil(szene, besitzer);
        setScene(szene);

        if (vorhandenes != null) {
            fuelleFelder(vorhandenes);
        }
        beobachteAenderungen();
        setOnCloseRequest(ereignis -> {
            if (!darfVerwerfen()) {
                ereignis.consume();
            }
        });
    }

    /**
     * Grund und Hinweis sind nur bei 0 % wählbar (B-F-16). Der Hinweis zeigt
     * immer den Text, der auf dem Beleg steht; selbst formuliert wird er nur
     * bei einer Steuerbefreiung, deren Vorschrift vom Umsatz abhängt.
     */
    private void richteNullsteuergrundEin() {
        grundWahl.getItems().addAll(Nullsteuergrund.values());
        grundWahl.setMaxWidth(Double.MAX_VALUE);
        grundWahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Nullsteuergrund grund) {
                return grund == null ? "" : grund.anzeigename();
            }

            @Override
            public Nullsteuergrund fromString(String text) {
                return null;
            }
        });
        steuerhinweisFeld.setPromptText("z. B. Umsatzsteuerfrei nach § 4 Nr. 21 UStG");
        steuerhinweisFeld.setTooltip(new Tooltip("Erscheint unter den Summen jedes Belegs und in der E-Rechnung"));
        grundWahl.disableProperty().bind(steuersatzWahl.valueProperty().isNotEqualTo(NULLSATZ));
        grundWahl.valueProperty().addListener((beobachtbar, alt, neu) ->
                steuerhinweisFeld.setText(neu == null || neu.brauchtEigenenHinweis() ? "" : neu.hinweis(null)));
        steuersatzWahl.valueProperty().addListener((beobachtbar, alt, neu) -> {
            if (!NULLSATZ.equals(neu)) {
                grundWahl.setValue(null);
            }
        });
        steuerhinweisFeld.disableProperty().bind(Bindings.createBooleanBinding(
                () -> grundWahl.getValue() == null || !grundWahl.getValue().brauchtEigenenHinweis(),
                grundWahl.valueProperty()));
    }

    private BorderPane baueOberflaeche() {
        GridPane formular = new GridPane();
        formular.setHgap(8);
        formular.setVgap(6);
        preisFeld.setTooltip(new Tooltip(
                "Pflichtfeld — z. B. 19,90 (Komma oder Punkt als Dezimaltrennzeichen)"));

        int zeile = 0;
        zeile = formularZeile(formular, zeile, "Bezeichnung: *", bezeichnungFeld);
        zeile = formularZeile(formular, zeile, "Beschreibung:", beschreibungFeld);
        zeile = formularZeile(formular, zeile, "Einzelpreis (netto): *", preisFeld);
        zeile = formularZeile(formular, zeile, "Steuersatz: *", steuersatzWahl);
        zeile = formularZeile(formular, zeile, "Grund für 0 %:", grundWahl);
        zeile = formularZeile(formular, zeile, "Steuerhinweis:", steuerhinweisFeld);
        zeile = formularZeile(formular, zeile, "Einheit:", einheitWahl);
        Label legende = new Label("* Pflichtfeld");
        legende.getStyleClass().add("pflichtfeld-legende");
        formular.add(legende, 0, zeile, 2, 1);

        liveMeldung.getStyleClass().add("feld-meldung");
        liveMeldung.setWrapText(true);

        Button abbrechen = new Button("Abbrechen");
        abbrechen.setCancelButton(true);
        abbrechen.setOnAction(e -> {
            if (darfVerwerfen()) {
                close();
            }
        });
        Button speichern = new Button("Speichern");
        speichern.setDefaultButton(true);
        speichern.setOnAction(e -> speichere());
        ButtonBar knoepfe = new ButtonBar();
        ButtonBar.setButtonData(abbrechen, ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonBar.setButtonData(speichern, ButtonBar.ButtonData.OK_DONE);
        knoepfe.getButtons().addAll(abbrechen, speichern);

        BorderPane wurzel = new BorderPane();
        wurzel.setPadding(new Insets(12));
        wurzel.setCenter(formular);
        BorderPane fuss = new BorderPane();
        fuss.setPadding(new Insets(10, 0, 0, 0));
        fuss.setLeft(liveMeldung);
        fuss.setRight(knoepfe);
        wurzel.setBottom(fuss);
        return wurzel;
    }

    private int formularZeile(GridPane formular, int zeile, String beschriftung, Control feld) {
        formular.add(new Label(beschriftung), 0, zeile);
        formular.add(feld, 1, zeile);
        return zeile + 1;
    }

    private void fuelleFelder(Produkt produkt) {
        bezeichnungFeld.setText(produkt.getBezeichnung());
        beschreibungFeld.setText(produkt.getBeschreibung() == null ? "" : produkt.getBeschreibung());
        preisFeld.setText(TabellenFormat.betragFuerEingabe(produkt.getEinzelpreisNetto()));
        steuersatzWahl.getSelectionModel().select(
                switch (produkt.getSteuersatz().stripTrailingZeros().toPlainString()) {
                    case "0.19" -> 0;
                    case "0.07" -> 1;
                    default -> 2;
                });
        einheitWahl.setValue(produkt.getEinheit() == null ? "" : produkt.getEinheit());
        grundWahl.setValue(produkt.getNullsteuergrund());
        if (produkt.getSteuerhinweis() != null) {
            steuerhinweisFeld.setText(produkt.getSteuerhinweis());
        }
    }

    /** Erst nach dem Vorbefüllen anmelden, damit nur Nutzereingaben zählen. */
    private void beobachteAenderungen() {
        for (TextField feld : new TextField[]{bezeichnungFeld, beschreibungFeld,
                preisFeld, einheitFeld, steuerhinweisFeld}) {
            feld.textProperty().addListener((beobachtbar, alt, neu) -> {
                ungespeichert = true;
                pruefeLive();
            });
        }
        steuersatzWahl.valueProperty().addListener(
                (beobachtbar, alt, neu) -> ungespeichert = true);
        grundWahl.valueProperty().addListener(
                (beobachtbar, alt, neu) -> ungespeichert = true);
    }

    /** Live-Prüfung des Preisformats während der Eingabe (Q-09). */
    private void pruefeLive() {
        preisFeld.getStyleClass().remove(FxMeldung.FEHLER_STIL);
        liveMeldung.setText("");
        if (preisFeld.getText().isBlank()) {
            return;
        }
        try {
            TabellenFormat.parseBetrag(preisFeld.getText());
        } catch (NumberFormatException e) {
            preisFeld.getStyleClass().add(FxMeldung.FEHLER_STIL);
            liveMeldung.setText("Der 'Einzelpreis (netto)' ist keine gültige Zahl: "
                    + preisFeld.getText());
        }
    }

    private void speichere() {
        // Leer bedeutet "Stück" (C62); nur freie Einheiten ohne Code sperren die E-Rechnung (A-F-33)
        String einheit = Einheiten.normalisiere(einheitFeld.getText());
        if (einheit != null && Einheiten.code(einheit) == null
                && !FxMeldung.bestaetige("Einheit bestätigen",
                "Für die Einheit „" + einheit + "“ gibt es keinen E-Rechnungs-Code. "
                        + "Belege mit diesem Produkt lassen sich nur als PDF ausgeben, "
                        + "nicht als E-Rechnung. Einheit trotzdem übernehmen?")) {
            return;
        }
        boolean erfolgreich = FxMeldung.mitFehlerbehandlung(felder, () -> {
            Produkt produkt = vorhandeneNummer == null
                    ? new Produkt()
                    : service.findeProdukt(vorhandeneNummer);
            produkt.setBezeichnung(bezeichnungFeld.getText().strip());
            produkt.setBeschreibung(leerZuNull(beschreibungFeld.getText()));
            produkt.setEinzelpreisNetto(parsePreis(preisFeld.getText()));
            produkt.setSteuersatz(gewaehlterSteuersatz());
            produkt.setEinheit(leerZuNull(einheitFeld.getText()));
            produkt.setNullsteuergrund(grundWahl.getValue());
            produkt.setSteuerhinweis(leerZuNull(steuerhinweisFeld.getText()));

            Produkt gespeichert = vorhandeneNummer == null
                    ? service.legeAn(produkt)
                    : service.aendere(produkt);
            ungespeichert = false;
            FxMeldung.zeige(Meldung.erfolg("Das Produkt wurde gespeichert. Produktnummer: "
                    + gespeichert.getProduktnummer()), felder);
        });
        if (erfolgreich) {
            close();
        }
    }

    /** Deutsches Betragsformat (siehe {@link TabellenFormat#parseBetrag}). */
    private static BigDecimal parsePreis(String text) {
        if (text.isBlank()) {
            throw new ValidierungsException("Einzelpreis",
                    "Das Pflichtfeld 'Einzelpreis (netto)' fehlt.");
        }
        try {
            return TabellenFormat.parseBetrag(text);
        } catch (NumberFormatException e) {
            throw new ValidierungsException("Einzelpreis",
                    "Der 'Einzelpreis (netto)' ist keine gültige Zahl (z. B. 1.500,00): " + text);
        }
    }

    private BigDecimal gewaehlterSteuersatz() {
        return switch (steuersatzWahl.getSelectionModel().getSelectedIndex()) {
            case 0 -> new BigDecimal("0.19");
            case 1 -> new BigDecimal("0.07");
            default -> new BigDecimal("0.00");
        };
    }

    /** Schutz vor Datenverlust: Nachfrage, wenn bereits Eingaben geändert wurden (D-F-02). */
    private boolean darfVerwerfen() {
        return !ungespeichert || FxMeldung.bestaetige("Eingaben verwerfen",
                "Die Eingaben gehen verloren. Maske wirklich schließen?");
    }

    private static String leerZuNull(String text) {
        String wert = text.strip();
        return wert.isEmpty() ? null : wert;
    }
}
