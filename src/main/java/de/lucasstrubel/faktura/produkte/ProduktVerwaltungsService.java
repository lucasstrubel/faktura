package de.lucasstrubel.faktura.produkte;

import de.lucasstrubel.faktura.gemeinsam.DatenBereich;
import de.lucasstrubel.faktura.gemeinsam.DatenGeaendertEreignis;
import de.lucasstrubel.faktura.gemeinsam.LoeschAbgelehntException;
import de.lucasstrubel.faktura.gemeinsam.Validierung;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Fachlogik der Produktverwaltung (Pflichtenheft Teil B):
 * Validierung (F-03, F-04), Nummernvergabe (F-02), Löschsperre
 * (F-08–F-10) sowie lesender Zugriff für Komponente A (F-14).
 */
@Service
public class ProduktVerwaltungsService implements ProduktService {

    /** Zulässige Steuersätze als Faktor (B-F-03). */
    private static final List<BigDecimal> ZULAESSIGE_STEUERSAETZE = List.of(
            new BigDecimal("0.00"), new BigDecimal("0.07"), new BigDecimal("0.19"));

    private final ProduktRepository repository;
    private final ProduktnummernGenerator nummernGenerator;
    private final ProduktReferenzPruefung referenzPruefung;
    private final ApplicationEventPublisher ereignisse;

    public ProduktVerwaltungsService(ProduktRepository repository,
                                     ProduktnummernGenerator nummernGenerator,
                                     ProduktReferenzPruefung referenzPruefung,
                                     ApplicationEventPublisher ereignisse) {
        this.repository = repository;
        this.nummernGenerator = nummernGenerator;
        this.referenzPruefung = referenzPruefung;
        this.ereignisse = ereignisse;
    }

    /**
     * Legt ein neues Produkt an und vergibt die Produktnummer (F-01, F-02).
     * Nummernvergabe und Speichern laufen in einer Transaktion — schlägt das
     * Speichern fehl, ist die Nummer nicht verbraucht.
     */
    @Transactional
    public Produkt legeAn(Produkt produkt) {
        bereinige(produkt);
        validiere(produkt);
        produkt.setProduktnummer(nummernGenerator.naechsteNummer());
        if (repository.findeNachNummer(produkt.getProduktnummer()) != null) {
            // Ein Nummernkreis, der eine vergebene Nummer liefert, darf nie
            // stillschweigend einen Bestandsdatensatz überschreiben (B-F-02)
            throw new IllegalStateException("Die Produktnummer " + produkt.getProduktnummer()
                    + " ist bereits vergeben; der Nummernkreis ist inkonsistent.");
        }
        Produkt gespeichert = repository.speichere(produkt);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.PRODUKTE));
        return gespeichert;
    }

    /**
     * Ändert ein bestehendes Produkt (F-05). Bereits erstellte Dokumente bleiben
     * unverändert, da Komponente A Preis und Steuersatz als Snapshot ablegt (F-06).
     */
    @Transactional
    public Produkt aendere(Produkt produkt) {
        if (produkt.getProduktnummer() == null) {
            throw new ValidierungsException("Produktnummer", "Das Produkt wurde noch nicht angelegt.");
        }
        if (repository.findeNachNummer(produkt.getProduktnummer()) == null) {
            throw new ValidierungsException("Produktnummer",
                    "Das Produkt " + produkt.getProduktnummer() + " existiert nicht.");
        }
        bereinige(produkt);
        validiere(produkt);
        Produkt gespeichert = repository.speichere(produkt);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.PRODUKTE));
        return gespeichert;
    }

    /**
     * Löscht ein nicht referenziertes Produkt (F-08); referenzierte Produkte
     * werden mit Hinweis abgelehnt (F-09, F-10).
     */
    @Transactional
    public void loescheProdukt(String produktnummer) {
        if (referenzPruefung.istProduktReferenziert(produktnummer)) {
            throw new LoeschAbgelehntException(
                    "Das Produkt " + produktnummer + " kann nicht gelöscht werden: "
                            + "es wird in Dokumenten verwendet.");
        }
        repository.loesche(produktnummer);
        ereignisse.publishEvent(new DatenGeaendertEreignis(DatenBereich.PRODUKTE));
    }

    public List<Produkt> alleSortiertNachBezeichnung() {
        return repository.alleSortiertNachBezeichnung();
    }

    @Override
    public List<Produkt> suche(String suchbegriff) {
        return repository.suche(suchbegriff);
    }

    @Override
    public Produkt findeProdukt(String produktnummer) {
        return repository.findeNachNummer(produktnummer);
    }

    /** Textfelder ohne führende/folgende Leerzeichen, leere optionale Felder als {@code null}. */
    private static void bereinige(Produkt produkt) {
        produkt.setBezeichnung(Validierung.bereinige(produkt.getBezeichnung()));
        produkt.setBeschreibung(Validierung.bereinige(produkt.getBeschreibung()));
        produkt.setEinheit(Einheiten.normalisiere(produkt.getEinheit()));
        produkt.setSteuerhinweis(Validierung.bereinige(produkt.getSteuerhinweis()));
    }

    /** Pflichtfeld- und Wertebereichsprüfung (F-03, F-04); benennt das betroffene Feld (Q-09). */
    private void validiere(Produkt produkt) {
        Validierung.pruefePflichtfeld(produkt.getBezeichnung(), "Bezeichnung");
        BigDecimal preis = produkt.getEinzelpreisNetto();
        if (preis == null) {
            throw new ValidierungsException("Einzelpreis",
                    "Das Pflichtfeld 'Einzelpreis (netto)' fehlt.");
        }
        if (preis.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidierungsException("Einzelpreis",
                    "Der 'Einzelpreis (netto)' muss größer oder gleich 0,00 sein.");
        }
        if (preis.stripTrailingZeros().scale() > 2) {
            // Belege rechnen mit Scale 2; ein Preis wie 10,005 würde im Beleg
            // still zu 10,01 gerundet und wiche vom Stammdatum ab (B-F-03)
            throw new ValidierungsException("Einzelpreis",
                    "Der 'Einzelpreis (netto)' darf höchstens 2 Nachkommastellen haben.");
        }
        produkt.setEinzelpreisNetto(preis.setScale(2, RoundingMode.UNNECESSARY));
        BigDecimal steuersatz = produkt.getSteuersatz();
        if (steuersatz == null) {
            throw new ValidierungsException("Steuersatz",
                    "Das Pflichtfeld 'Steuersatz' fehlt.");
        }
        boolean zulaessig = ZULAESSIGE_STEUERSAETZE.stream()
                .anyMatch(s -> s.compareTo(steuersatz) == 0);
        if (!zulaessig) {
            throw new ValidierungsException("Steuersatz",
                    "Unzulässiger 'Steuersatz' " + steuersatz + "; zulässig sind 0.00, 0.07 und 0.19.");
        }
        pruefeNullsteuergrund(produkt);
    }

    /**
     * 0 % braucht einen Grund, sonst fehlt dem Beleg der gesetzliche Hinweis
     * (B-F-16). Angaben, die zur Auswahl nicht passen, entfallen: Ein Grund an
     * einem besteuerten Produkt käme bei einem späteren Wechsel auf 0 %
     * unbemerkt auf den Beleg.
     */
    private static void pruefeNullsteuergrund(Produkt produkt) {
        if (produkt.getSteuersatz().signum() != 0) {
            produkt.setNullsteuergrund(null);
            produkt.setSteuerhinweis(null);
            return;
        }
        Nullsteuergrund grund = produkt.getNullsteuergrund();
        if (grund == null) {
            throw new ValidierungsException("Grund für 0 %",
                    "Bei 0 % Umsatzsteuer ist der 'Grund für 0 %' ein Pflichtfeld (B-F-16).");
        }
        if (!grund.brauchtEigenenHinweis()) {
            produkt.setSteuerhinweis(null);
        } else if (produkt.getSteuerhinweis() == null) {
            throw new ValidierungsException("Steuerhinweis", "Der 'Steuerhinweis' fehlt; er nennt auf "
                    + "dem Beleg die Befreiung, z. B. „Umsatzsteuerfrei nach § 4 Nr. 21 UStG“ (B-F-16).");
        }
    }
}
