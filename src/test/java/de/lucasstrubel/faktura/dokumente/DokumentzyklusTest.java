package de.lucasstrubel.faktura.dokumente;

import de.lucasstrubel.faktura.firma.Firmenprofil;
import de.lucasstrubel.faktura.firma.FirmenprofilService;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;
import de.lucasstrubel.faktura.kunden.Kunde;
import de.lucasstrubel.faktura.kunden.KundenService;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;
import de.lucasstrubel.faktura.produkte.Produkt;
import de.lucasstrubel.faktura.produkte.ProduktService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Modultestplan Komponente A (Dokument Modultestplan.md): TC-01 bis TC-13,
 * dazu die Weiterentwicklung (DZ-01 bis DZ-10 aus 3.0: Stornorechnung,
 * Zahlungseingang, Leistungsdatum, Datumsprüfung, Aussteller-Snapshot,
 * Pflichtprofil, Nummernschutz, Umsatzsteuer je Satz; ab DZ-11 aus 3.3:
 * weitere Folgebelege, Storno beim Kunden, Zahlung zurücknehmen, Empfänger,
 * Entwürfe, 0 %).
 * Die Schnittstellen der Komponenten B und C werden durch Stubs ersetzt,
 * der PDF-Export durch einen No-Op-Stub.
 */
class DokumentzyklusTest {

    private static final String KUNDE_NR = "K-000001";
    private static final String PRODUKT_NR = "P-000001";

    @TempDir
    Path tempDir;

    private JsonDokumentRepository repository;
    private EinfacherBelegnummernGenerator nummernGenerator;
    private Kunde kunde;
    /** Zweiter Kunde des Stubs, sobald ein Test ihn braucht. */
    private Kunde weitererKunde;
    private Map<String, Produkt> produkte;
    private StandardDokumentService service;
    /** Aktuelles Firmenprofil des Stubs; {@code null} = noch keines gespeichert. */
    private Firmenprofil firmenprofil;

    @BeforeEach
    void setUp() {
        repository = new JsonDokumentRepository(tempDir.resolve("dokumente.json"));
        nummernGenerator = new EinfacherBelegnummernGenerator();

        kunde = new Kunde("Muster GmbH", "Hauptstr. 1", "68163", "Mannheim");
        kunde.setKundennummer(KUNDE_NR);
        KundenService kundenStub = new KundenService() {
            @Override
            public Kunde findeKunde(String kundennummer) {
                if (weitererKunde != null && weitererKunde.getKundennummer().equals(kundennummer)) {
                    return weitererKunde;
                }
                return KUNDE_NR.equals(kundennummer) ? kunde : null;
            }

            @Override
            public List<Kunde> suche(String suchbegriff) {
                return List.of(kunde);
            }
        };

        produkte = new HashMap<>();
        produkte.put(PRODUKT_NR, produkt(PRODUKT_NR, "Beratungsstunde", "50.00", "0.19"));
        ProduktService produktStub = new ProduktService() {
            @Override
            public Produkt findeProdukt(String produktnummer) {
                return produkte.get(produktnummer);
            }

            @Override
            public List<Produkt> suche(String suchbegriff) {
                return List.copyOf(produkte.values());
            }
        };

        firmenprofil = TestBelege.FIRMA;
        FirmenprofilService firmenStub = new FirmenprofilService(null) {
            @Override
            public Optional<Firmenprofil> lade() {
                return Optional.ofNullable(firmenprofil);
            }
        };

        PdfExporter pdfStub = (dokument, ziel) -> { };
        service = new StandardDokumentService(repository, nummernGenerator,
                kundenStub, produktStub, firmenStub, pdfStub, ereignis -> { });
    }

    private static Produkt produkt(String nummer, String bezeichnung, String preis, String steuersatz) {
        Produkt produkt = new Produkt(bezeichnung, new BigDecimal(preis), new BigDecimal(steuersatz));
        produkt.setProduktnummer(nummer);
        return produkt;
    }

    @Test
    @DisplayName("TC-01: Position 100.00 EUR @ 0.19 -> Steuer 19.00, Brutto 119.00")
    void tc01SteuerUndBruttoEinerPosition() {
        Dokumentposition position = new Dokumentposition(
                PRODUKT_NR, "Test", 1, new BigDecimal("100.00"), new BigDecimal("0.19"));
        assertEquals(new BigDecimal("19.00"), position.getSteuerbetrag());
        assertEquals(new BigDecimal("119.00"), position.getPositionssummeBrutto());
    }

    @Test
    @DisplayName("TC-02: Einzelpreis 50.00 EUR, Menge 3 -> Positionssumme 150.00")
    void tc02Positionssumme() {
        Dokumentposition position = new Dokumentposition(
                PRODUKT_NR, "Test", 3, new BigDecimal("50.00"), new BigDecimal("0.19"));
        assertEquals(new BigDecimal("150.00"), position.getPositionssummeNetto());
    }

    @Test
    @DisplayName("TC-03: Beleg mit 150.00 @ 0.19 und 50.00 @ 0.07 -> 200.00 / 32.00 / 232.00")
    void tc03BelegSummen() {
        Rechnung rechnung = new Rechnung();
        rechnung.setBelegnummer("R-2026-000001");
        rechnung.setzePositionen(List.of(
                new Dokumentposition("P-1", "A", 1, new BigDecimal("150.00"), new BigDecimal("0.19")),
                new Dokumentposition("P-2", "B", 1, new BigDecimal("50.00"), new BigDecimal("0.07"))));
        assertEquals(new BigDecimal("200.00"), rechnung.getSummeNetto());
        assertEquals(new BigDecimal("32.00"), rechnung.getSummeSteuer());
        assertEquals(new BigDecimal("232.00"), rechnung.getSummeBrutto());
    }

    @Test
    @DisplayName("TC-04: letzte Rechnungsnummer R-2026-000123 -> naechste R-2026-000124 (lückenlos)")
    void tc04LueckenloseRechnungsnummer() {
        repository.speichere(TestBelege.rechnung("R-2026-000123", DokumentStatus.OFFEN));
        EinfacherBelegnummernGenerator generator =
                EinfacherBelegnummernGenerator.ausRepository(repository);
        assertEquals("R-2026-000124", generator.naechsteNummer(Belegtyp.RECHNUNG, 2026));
    }

    @Test
    @DisplayName("TC-05: Zähler 7, Jahr 2026 -> R-2026-000007 (führende Nullen, String)")
    void tc05NummernFormat() {
        nummernGenerator.setzeZaehler(Belegtyp.RECHNUNG, 2026, 7);
        assertEquals("R-2026-000007", nummernGenerator.naechsteNummer(Belegtyp.RECHNUNG, 2026));
    }

    @Test
    @DisplayName("TC-06: kein Zahlungsziel -> Standard +14 Tage (GR-06)")
    void tc06StandardZahlungsziel() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)),
                LocalDate.of(2026, 6, 9), null);
        assertEquals(LocalDate.of(2026, 6, 23), rechnung.getZahlungsziel());
    }

    @Test
    @DisplayName("TC-07: abweichendes Zahlungsziel wird übernommen")
    void tc07AbweichendesZahlungsziel() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)),
                LocalDate.of(2026, 6, 9), LocalDate.of(2026, 7, 31));
        assertEquals(LocalDate.of(2026, 7, 31), rechnung.getZahlungsziel());
    }

    @Test
    @DisplayName("TC-08: Änderung einer versendeten Rechnung wirft IllegalStateException (GR-02)")
    void tc08UnveraenderlichkeitVersendet() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);
        service.versende(rechnung.getBelegnummer());
        Rechnung versendet = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertThrows(IllegalStateException.class, () -> versendet.setzePositionen(List.of(
                new Dokumentposition("P-9", "Neu", 1, new BigDecimal("1.00"), new BigDecimal("0.19")))));
    }

    @Test
    @DisplayName("TC-09: Storno einer offenen Rechnung -> STORNIERT, nicht mehr offen, mit Datum und Benutzer protokolliert (BA-14)")
    void tc09Storno() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);
        service.storniere(rechnung.getBelegnummer());

        Rechnung storniert = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertEquals(DokumentStatus.STORNIERT, storniert.getStatus());
        assertTrue(service.offeneRechnungen().stream()
                .noneMatch(r -> r.getBelegnummer().equals(rechnung.getBelegnummer())));
        assertNotNull(storniert.getStorniertAm());
        assertEquals(StandardDokumentService.SYSTEM_BENUTZER, storniert.getStorniertVon());
    }

    @Test
    @DisplayName("TC-10: AB aus Angebot übernimmt Kunde, Positionen, Mengen und Rückreferenz (GR-05)")
    void tc10FolgebelegAusAngebot() {
        produkte.put("P-000002", produkt("P-000002", "Zweitprodukt", "10.00", "0.07"));
        Angebot angebot = service.erstelleAngebot(KUNDE_NR, List.of(
                new Positionsangabe(PRODUKT_NR, 2),
                new Positionsangabe("P-000002", 5)), null);

        Dokument folgebeleg = service.erzeugeFolgebeleg(angebot.getBelegnummer());

        assertTrue(folgebeleg instanceof Auftragsbestaetigung);
        assertEquals(angebot.getBelegnummer(), folgebeleg.getVorgaengerNr());
        assertEquals(angebot.getKundenReferenz(), folgebeleg.getKundenReferenz());
        assertEquals(2, folgebeleg.getPositionen().size());
        assertEquals(2, folgebeleg.getPositionen().get(0).getMenge());
        assertEquals(5, folgebeleg.getPositionen().get(1).getMenge());
    }

    @Test
    @DisplayName("TC-11: Produktpreisänderung lässt bestehende Rechnung unverändert (Snapshot, GR-03)")
    void tc11Snapshot() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);

        produkte.put(PRODUKT_NR, produkt(PRODUKT_NR, "Beratungsstunde", "80.00", "0.19"));

        Rechnung gelesen = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertEquals(new BigDecimal("50.00"), gelesen.getPositionen().get(0).getEinzelpreisNetto());
    }

    @Test
    @DisplayName("TC-12: fehlender Kunde bzw. fehlende Position -> Validierungsfehler benennt Pflichtfeld")
    void tc12PflichtfeldValidierung() {
        ValidierungsException ohneKunde = assertThrows(ValidierungsException.class,
                () -> service.erstelleRechnung(null,
                        List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.now(), null));
        assertEquals("Kunde", ohneKunde.getFeldname());

        ValidierungsException ohnePosition = assertThrows(ValidierungsException.class,
                () -> service.erstelleRechnung(KUNDE_NR, List.of(), LocalDate.now(), null));
        assertEquals("Position", ohnePosition.getFeldname());
    }

    @Test
    @DisplayName("TC-13: vollständige Rechnung mit allen Pflichtangaben gemäß § 14 UStG")
    void tc13VollstaendigeRechnung() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 2)), LocalDate.of(2026, 6, 9), null);

        Rechnung gespeichert = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertNotNull(gespeichert);
        assertTrue(gespeichert.getBelegnummer().startsWith("R-2026-"));
        assertEquals(LocalDate.of(2026, 6, 9), gespeichert.getDatum());
        assertEquals(LocalDate.of(2026, 6, 9), gespeichert.getLeistungsdatum());
        assertEquals("Muster GmbH", gespeichert.getKundeName());
        assertEquals("Hauptstr. 1, 68163 Mannheim", gespeichert.getKundeAnschrift());
        assertEquals(1, gespeichert.getPositionen().size());
        assertEquals(new BigDecimal("0.19"), gespeichert.getPositionen().get(0).getSteuersatz());
        assertEquals(new BigDecimal("100.00"), gespeichert.getSummeNetto());
        assertEquals(new BigDecimal("19.00"), gespeichert.getSummeSteuer());
        assertEquals(new BigDecimal("119.00"), gespeichert.getSummeBrutto());
        assertNotNull(gespeichert.getZahlungsziel());
        assertFalse(service.offeneRechnungen().isEmpty());
    }

    private Rechnung versendeteRechnung() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 2)), LocalDate.now(), null);
        service.versende(rechnung.getBelegnummer());
        return rechnung;
    }

    @Test
    @DisplayName("DZ-01: Storno einer versendeten Rechnung erzeugt eine Stornorechnung mit negativen Mengen (A-F-29)")
    void dz01StornorechnungFuerVersendeteRechnung() {
        Rechnung original = versendeteRechnung();

        Rechnung storno = service.storniere(original.getBelegnummer());

        assertTrue(storno.istStornorechnung());
        assertEquals(original.getBelegnummer(), storno.getStornoZu());
        assertEquals(original.getBelegnummer(), storno.getVorgaengerNr());
        assertTrue(storno.getBelegnummer().startsWith("R-"), "eigene Nummer aus dem Rechnungskreis");
        assertFalse(storno.getBelegnummer().equals(original.getBelegnummer()));
        assertEquals(-2, storno.getPositionen().get(0).getMenge());
        assertEquals(new BigDecimal("-119.00"), storno.getSummeBrutto());
        assertEquals(original.getKundeName(), storno.getKundeName());
        assertNull(storno.getZahlungsziel(), "eine Stornorechnung wird nicht bezahlt");

        Rechnung gelesen = (Rechnung) repository.findeNachNummer(original.getBelegnummer());
        assertEquals(DokumentStatus.STORNIERT, gelesen.getStatus());
        assertEquals(new BigDecimal("119.00"), gelesen.getSummeBrutto(), "Original bleibt unverändert");
    }

    @Test
    @DisplayName("DZ-02: Eine offene Rechnung wird ohne Stornorechnung storniert; Stornorechnungen sind weder stornier- noch bezahlbar")
    void dz02StornoregelnOffenUndStornorechnung() {
        Rechnung offen = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.now(), null);
        Rechnung ergebnis = service.storniere(offen.getBelegnummer());
        assertFalse(ergebnis.istStornorechnung());
        assertEquals(1, repository.alle().size(), "keine zusätzliche Stornorechnung");

        Rechnung storno = service.storniere(versendeteRechnung().getBelegnummer());
        assertThrows(IllegalStateException.class, () -> service.storniere(storno.getBelegnummer()));
        assertThrows(IllegalStateException.class,
                () -> service.markiereBezahlt(storno.getBelegnummer(), LocalDate.now()));
    }

    @Test
    @DisplayName("DZ-03: Zahlungseingang einer versendeten Rechnung wird erfasst, der Inhalt bleibt gesperrt (A-F-28)")
    void dz03Zahlungseingang() {
        Rechnung rechnung = versendeteRechnung();
        LocalDate heute = LocalDate.now();

        service.markiereBezahlt(rechnung.getBelegnummer(), heute);

        Rechnung gelesen = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertTrue(gelesen.istBezahlt());
        assertEquals(heute, gelesen.getBezahltAm());
        assertEquals(DokumentStatus.VERSENDET, gelesen.getStatus());
        assertThrows(IllegalStateException.class, () -> gelesen.setZahlungsziel(heute));
        assertThrows(IllegalStateException.class,
                () -> service.markiereBezahlt(rechnung.getBelegnummer(), heute), "nur einmal");
        assertThrows(IllegalStateException.class,
                () -> service.storniere(rechnung.getBelegnummer()), "bezahlt = nicht stornierbar");
    }

    @Test
    @DisplayName("DZ-04: Zahlungsdatum ist Pflicht und darf nicht vor dem Rechnungsdatum liegen (A-F-28)")
    void dz04Zahlungsdatum() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);
        assertEquals("Zahlungsdatum", assertThrows(ValidierungsException.class,
                () -> service.markiereBezahlt(rechnung.getBelegnummer(), null)).getFeldname());
        assertEquals("Zahlungsdatum", assertThrows(ValidierungsException.class,
                () -> service.markiereBezahlt(rechnung.getBelegnummer(), LocalDate.of(2026, 6, 1)))
                .getFeldname());
    }

    @Test
    @DisplayName("DZ-05: Rechnung aus Lieferschein übernimmt das Lieferdatum als Leistungsdatum (A-F-31)")
    void dz05LeistungsdatumAusLieferschein() {
        LocalDate lieferdatum = LocalDate.now().minusDays(20);
        Lieferschein lieferschein = service.erstelleLieferschein(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), lieferdatum);

        Rechnung rechnung = (Rechnung) service.erzeugeFolgebeleg(lieferschein.getBelegnummer());

        assertEquals(lieferdatum, rechnung.getLeistungsdatum());
        assertEquals(LocalDate.now(), rechnung.getDatum());
    }

    @Test
    @DisplayName("DZ-06: Abweichendes Leistungsdatum wird übernommen; Zahlungsziel/Gültigkeit vor dem Belegdatum abgelehnt (A-F-31, A-F-32)")
    void dz06DatumsangabenWerdenGeprueft() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9),
                LocalDate.of(2026, 5, 31), null);
        assertEquals(LocalDate.of(2026, 5, 31), rechnung.getLeistungsdatum());

        assertEquals("Zahlungsziel", assertThrows(ValidierungsException.class,
                () -> service.erstelleRechnung(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)),
                        LocalDate.of(2026, 6, 9), LocalDate.of(2026, 6, 1))).getFeldname());
        assertEquals("Gültig bis", assertThrows(ValidierungsException.class,
                () -> service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)),
                        LocalDate.now().minusDays(1))).getFeldname());
    }

    @Test
    @DisplayName("DZ-07: Belege speichern das Firmenprofil als Snapshot; spätere Änderungen wirken nicht zurück (A-F-27)")
    void dz07AusstellerSnapshot() {
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.now(), null);

        firmenprofil = new Firmenprofil("Umbenannt GmbH", "Neuweg 9", "69115", "Heidelberg",
                "DE123456789", null, null, null, null, null, null);

        Rechnung gelesen = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertEquals(TestBelege.FIRMA, gelesen.getAussteller());
    }

    @Test
    @DisplayName("DZ-08: Ohne Firmenprofil bzw. ohne Steuerkennung kein Beleg — und keine verbrauchte Nummer (A-F-26, GR-01)")
    void dz08PflichtprofilOhneNummernverbrauch() {
        firmenprofil = null;
        assertEquals("Firmenprofil", assertThrows(ValidierungsException.class,
                () -> service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)), null))
                .getFeldname());

        firmenprofil = new Firmenprofil("Ohne Steuer", "Weg 1", "68163", "Mannheim",
                null, null, null, null, null, null, null);
        assertEquals("Steuernummer", assertThrows(ValidierungsException.class,
                () -> service.erstelleRechnung(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)),
                        LocalDate.of(2026, 6, 9), null)).getFeldname());

        firmenprofil = TestBelege.FIRMA;
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);
        assertEquals("R-2026-000001", rechnung.getBelegnummer());
    }

    @Test
    @DisplayName("DZ-09: Liefert der Nummernkreis eine vergebene Nummer, wird nichts überschrieben (GR-01, GR-02)")
    void dz09VergebeneNummerWirdNichtUeberschrieben() {
        Rechnung erste = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), LocalDate.of(2026, 6, 9), null);
        nummernGenerator.setzeZaehler(Belegtyp.RECHNUNG, 2026, 1);

        assertThrows(IllegalStateException.class, () -> service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 5)), LocalDate.of(2026, 6, 9), null));
        Rechnung gelesen = (Rechnung) repository.findeNachNummer(erste.getBelegnummer());
        assertEquals(1, gelesen.getPositionen().get(0).getMenge());
    }

    @Test
    @DisplayName("DZ-10: Umsatzsteuer je Steuersatz — 7 % und 19 % getrennt ausgewiesen (A-F-25)")
    void dz10SteueraufschluesselungJeSatz() {
        Rechnung rechnung = new Rechnung();
        rechnung.setzePositionen(List.of(
                new Dokumentposition("P-1", "A", 3, new BigDecimal("0.35"), new BigDecimal("0.19")),
                new Dokumentposition("P-2", "B", 1, new BigDecimal("0.35"), new BigDecimal("0.19")),
                new Dokumentposition("P-3", "C", 1, new BigDecimal("50.00"), new BigDecimal("0.07"))));

        List<Steuerzeile> zeilen = rechnung.steueraufschluesselung();
        assertEquals(2, zeilen.size());
        assertEquals(new BigDecimal("50.00"), zeilen.get(0).netto());
        assertEquals(new BigDecimal("3.50"), zeilen.get(0).steuer());
        assertEquals(new BigDecimal("1.40"), zeilen.get(1).netto());
        // 1,40 × 0,19 = 0,266 → 0,27, einmal je Satz gerundet
        assertEquals(new BigDecimal("0.27"), zeilen.get(1).steuer());
        assertEquals(new BigDecimal("3.77"), rechnung.getSummeSteuer());
        assertEquals(new BigDecimal("55.17"), rechnung.getSummeBrutto());
    }

    @Test
    @DisplayName("DZ-11: Ein weiterer Folgebeleg entsteht nur nach Bestätigung — keine zweite Rechnung aus Versehen (A-F-34)")
    void dz11WeitererFolgebelegNurNachBestaetigung() {
        Lieferschein lieferschein = service.erstelleLieferschein(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        Dokument erste = service.erzeugeFolgebeleg(lieferschein.getBelegnummer());

        IllegalStateException fehler = assertThrows(IllegalStateException.class,
                () -> service.erzeugeFolgebeleg(lieferschein.getBelegnummer()));
        assertTrue(fehler.getMessage().contains(erste.getBelegnummer()), fehler.getMessage());
        assertEquals(2, repository.alle().size(), "keine zweite Rechnung");

        Dokument zweite = service.erzeugeFolgebeleg(lieferschein.getBelegnummer(), true);
        assertTrue(zweite.getBelegnummer().endsWith("-000002"), "die Ablehnung verbraucht keine Nummer (GR-01)");
        assertEquals(2, service.gueltigeFolgebelege(lieferschein.getBelegnummer()).size());
    }

    @Test
    @DisplayName("DZ-12: Nach einer Stornierung entsteht der Folgebeleg wieder ohne Bestätigung (A-F-34)")
    void dz12FolgebelegNachStornierung() {
        Lieferschein lieferschein = service.erstelleLieferschein(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        Dokument erste = service.erzeugeFolgebeleg(lieferschein.getBelegnummer());
        service.versende(erste.getBelegnummer());
        service.storniere(erste.getBelegnummer());

        assertTrue(service.gueltigeFolgebelege(lieferschein.getBelegnummer()).isEmpty());
        assertTrue(service.gueltigeFolgebelege(erste.getBelegnummer()).isEmpty(),
                "die Stornorechnung ist kein Folgebeleg");
        assertEquals(lieferschein.getBelegnummer(),
                service.erzeugeFolgebeleg(lieferschein.getBelegnummer()).getVorgaengerNr());
    }

    @Test
    @DisplayName("DZ-13: Eine offene Rechnung, die der Kunde schon hat, erhält beim Storno eine Stornorechnung (A-F-29)")
    void dz13OffeneRechnungBeimKunden() {
        Rechnung offen = service.erstelleRechnung(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 2)), LocalDate.now(), null);

        Rechnung storno = service.storniere(offen.getBelegnummer(), true);

        assertEquals(offen.getBelegnummer(), storno.getStornoZu());
        assertEquals(new BigDecimal("-119.00"), storno.getSummeBrutto());
        assertEquals(DokumentStatus.STORNIERT,
                repository.findeNachNummer(offen.getBelegnummer()).getStatus());
        Rechnung versendet = versendeteRechnung();
        assertTrue(service.storniere(versendet.getBelegnummer(), false).istStornorechnung(),
                "nach dem Versand entsteht sie immer");
    }

    @Test
    @DisplayName("DZ-14: Ein Zahlungseingang lässt sich zurücknehmen; danach ist die Rechnung offen und stornierbar (A-F-28)")
    void dz14ZahlungZuruecknehmen() {
        Rechnung rechnung = versendeteRechnung();
        assertThrows(IllegalStateException.class,
                () -> service.nimmZahlungZurueck(rechnung.getBelegnummer()), "nichts erfasst");
        service.markiereBezahlt(rechnung.getBelegnummer(), LocalDate.now());

        service.nimmZahlungZurueck(rechnung.getBelegnummer());

        Rechnung gelesen = (Rechnung) repository.findeNachNummer(rechnung.getBelegnummer());
        assertFalse(gelesen.istBezahlt());
        assertEquals(DokumentStatus.VERSENDET, gelesen.getStatus());
        assertTrue(service.storniere(rechnung.getBelegnummer()).istStornorechnung());

        Angebot angebot = service.erstelleAngebot(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        assertEquals("Beleg", assertThrows(ValidierungsException.class,
                () -> service.nimmZahlungZurueck(angebot.getBelegnummer())).getFeldname());
    }

    @Test
    @DisplayName("DZ-15: Ein Zahlungsdatum in der Zukunft wird abgelehnt (A-F-28)")
    void dz15ZahlungsdatumInDerZukunft() {
        Rechnung rechnung = versendeteRechnung();
        assertEquals("Zahlungsdatum", assertThrows(ValidierungsException.class,
                () -> service.markiereBezahlt(rechnung.getBelegnummer(), LocalDate.now().plusDays(1)))
                .getFeldname());
        assertFalse(((Rechnung) repository.findeNachNummer(rechnung.getBelegnummer())).istBezahlt());
    }

    @Test
    @DisplayName("DZ-16: Neue Belege speichern Land und USt-IdNr. des Kunden; Folgebeleg und Stornorechnung übernehmen sie (GR-05, A-F-38)")
    void dz16EmpfaengerImZyklus() {
        kunde.setLand("AT");
        kunde.setUstIdNr("ATU12345678");
        Angebot angebot = service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        Empfaenger erwartet = new Empfaenger("Hauptstr. 1", "68163", "Mannheim", "AT", "ATU12345678");
        assertEquals(erwartet, angebot.getEmpfaenger());

        kunde.setLand("CH");
        Dokument lieferschein = service.erzeugeFolgebeleg(
                service.erzeugeFolgebeleg(angebot.getBelegnummer()).getBelegnummer());
        Dokument rechnung = service.erzeugeFolgebeleg(lieferschein.getBelegnummer());
        assertEquals(erwartet, rechnung.getEmpfaenger());
        assertEquals(erwartet, repository.findeNachNummer(rechnung.getBelegnummer()).getEmpfaenger(), "JSON-Rundreise");
        assertEquals(erwartet, service.storniere(rechnung.getBelegnummer(), true).getEmpfaenger());
    }

    @Test
    @DisplayName("DZ-17: Der Folgebeleg eines Belegs vor 3.3 erhält das Land aus den Stammdaten (A-F-38)")
    void dz17EmpfaengerAusAltbestand() {
        Angebot angebot = service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        angebot.setzeKunde(KUNDE_NR, "Muster GmbH", "Hauptstr. 1, 68163 Mannheim");
        repository.speichere(angebot);
        assertNull(repository.findeNachNummer(angebot.getBelegnummer()).getEmpfaenger());

        assertEquals("DE", service.erzeugeFolgebeleg(angebot.getBelegnummer()).getEmpfaenger().land());
    }

    @Test
    @DisplayName("DZ-18: Entwurf ändern — behaltene Positionen behalten ihren Preis, neue erhalten den aktuellen, Nummer und Datum bleiben (A-F-35)")
    void dz18EntwurfAendern() {
        Angebot angebot = service.erstelleAngebot(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1), new Positionsangabe(PRODUKT_NR, 2)), null);
        produkte.put(PRODUKT_NR, produkt(PRODUKT_NR, "Beratung neu", "60.00", "0.19"));
        kunde.setStrasse("Neue Str. 2");
        LocalDate gueltigBis = LocalDate.now().plusDays(5);

        service.aendere(angebot.getBelegnummer(), KUNDE_NR, List.of(
                new Positionsangabe(PRODUKT_NR, 3, 1), new Positionsangabe(PRODUKT_NR, 1)), gueltigBis);

        Angebot gelesen = (Angebot) repository.findeNachNummer(angebot.getBelegnummer());
        assertEquals(1, repository.alle().size(), "dieselbe Belegnummer");
        assertEquals(angebot.getDatum(), gelesen.getDatum());
        assertEquals(gueltigBis, gelesen.getGueltigBis());
        assertEquals(DokumentStatus.ENTWURF, gelesen.getStatus());
        assertEquals("Neue Str. 2", gelesen.getEmpfaenger().strasse());
        assertEquals(List.of("Beratungsstunde", "Beratung neu"),
                gelesen.getPositionen().stream().map(Dokumentposition::getBezeichnung).toList());
        assertEquals(new BigDecimal("150.00"), gelesen.getPositionen().get(0).getPositionssummeNetto());
        assertEquals(new BigDecimal("210.00"), gelesen.getSummeNetto());
        assertEquals(new BigDecimal("249.90"), gelesen.getSummeBrutto());
    }

    @Test
    @DisplayName("DZ-19: Nicht änderbar sind Rechnungen, versendete Belege, Belege mit gültigem Folgebeleg und der Kunde eines Folgebelegs (A-F-35, GR-02, GR-05)")
    void dz19AendernAbgelehnt() {
        List<Positionsangabe> positionen = List.of(new Positionsangabe(PRODUKT_NR, 1));
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR, positionen, LocalDate.now(), null);
        assertEquals("Beleg", assertThrows(ValidierungsException.class,
                () -> service.aendere(rechnung.getBelegnummer(), KUNDE_NR, positionen, null)).getFeldname());

        Angebot angebot = service.erstelleAngebot(KUNDE_NR, positionen, null);
        Dokument auftrag = service.erzeugeFolgebeleg(angebot.getBelegnummer());
        assertTrue(assertThrows(IllegalStateException.class,
                () -> service.aendere(angebot.getBelegnummer(), KUNDE_NR, positionen, null))
                .getMessage().contains(auftrag.getBelegnummer()));

        weitererKunde = new Kunde("Anders AG", "Weg 2", "68163", "Mannheim");
        weitererKunde.setKundennummer("K-000002");
        assertEquals("Kunde", assertThrows(ValidierungsException.class,
                () -> service.aendere(auftrag.getBelegnummer(), "K-000002", positionen, null)).getFeldname());

        service.versende(auftrag.getBelegnummer());
        assertThrows(IllegalStateException.class,
                () -> service.aendere(auftrag.getBelegnummer(), KUNDE_NR, positionen, null));
    }

    @Test
    @DisplayName("DZ-20: Eine abgelehnte Änderung lässt den Entwurf unverändert (A-F-32, A-F-35)")
    void dz20AbgelehnteAenderungOhneWirkung() {
        Angebot angebot = service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 2)), null);
        String nummer = angebot.getBelegnummer();
        LocalDate gueltigBis = angebot.getGueltigBis();

        assertEquals("Gültig bis", assertThrows(ValidierungsException.class, () -> service.aendere(nummer,
                KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 5, 0)), LocalDate.now().minusDays(1)))
                .getFeldname());
        assertEquals("Position", assertThrows(ValidierungsException.class, () -> service.aendere(nummer,
                KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 5, 7)), null)).getFeldname());
        assertEquals("Position", assertThrows(ValidierungsException.class, () -> service.aendere(nummer,
                KUNDE_NR, List.of(), null)).getFeldname());

        Angebot gelesen = (Angebot) repository.findeNachNummer(nummer);
        assertEquals(2, gelesen.getPositionen().get(0).getMenge());
        assertEquals(gueltigBis, gelesen.getGueltigBis());
    }

    @Test
    @DisplayName("DZ-21: Lieferschein ändern — anderes Lieferdatum, ohne Angabe das Belegdatum (A-F-35)")
    void dz21LieferscheinAendern() {
        List<Positionsangabe> positionen = List.of(new Positionsangabe(PRODUKT_NR, 1));
        Lieferschein lieferschein = service.erstelleLieferschein(KUNDE_NR, positionen, null);
        LocalDate spaeter = LocalDate.now().plusDays(3);

        assertEquals(spaeter, ((Lieferschein) service.aendere(lieferschein.getBelegnummer(), KUNDE_NR,
                positionen, spaeter)).getLieferdatum());
        assertEquals(lieferschein.getDatum(), ((Lieferschein) service.aendere(lieferschein.getBelegnummer(),
                KUNDE_NR, positionen, null)).getLieferdatum());
    }

    @Test
    @DisplayName("DZ-22: Angebot, Auftragsbestätigung und Lieferschein lassen sich auch versendet stornieren, aber erst nach ihrem Folgebeleg (A-F-36)")
    void dz22VorstufenStornieren() {
        Angebot angebot = service.erstelleAngebot(KUNDE_NR, List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        String nummer = angebot.getBelegnummer();
        service.versende(nummer);
        Dokument auftrag = service.erzeugeFolgebeleg(nummer);
        assertThrows(IllegalStateException.class, () -> service.zieheZurueck(nummer));

        service.zieheZurueck(auftrag.getBelegnummer());
        Dokument storniert = service.zieheZurueck(nummer);

        assertEquals(DokumentStatus.STORNIERT, storniert.getStatus());
        assertEquals(LocalDate.now(), storniert.getStorniertAm());
        assertEquals(StandardDokumentService.SYSTEM_BENUTZER, storniert.getStorniertVon());
        assertEquals(new BigDecimal("50.00"), storniert.getSummeNetto(), "der Inhalt bleibt");
        assertThrows(IllegalStateException.class, () -> service.zieheZurueck(nummer), "nur einmal");
        assertThrows(IllegalStateException.class, () -> service.versende(nummer));
        assertThrows(IllegalStateException.class, () -> service.erzeugeFolgebeleg(nummer, true));
    }

    @Test
    @DisplayName("DZ-23: Nach der Stornierung einer Rechnung entsteht aus ihrem Lieferschein ohne Rückfrage eine neue; Rechnungen gehen den Weg nach A-F-29 (A-F-34, A-F-36)")
    void dz23NeueRechnungNachStorno() {
        Lieferschein lieferschein = service.erstelleLieferschein(KUNDE_NR,
                List.of(new Positionsangabe(PRODUKT_NR, 1)), null);
        Dokument rechnung = service.erzeugeFolgebeleg(lieferschein.getBelegnummer());
        assertEquals("Beleg", assertThrows(ValidierungsException.class,
                () -> service.zieheZurueck(rechnung.getBelegnummer())).getFeldname());

        service.storniere(rechnung.getBelegnummer(), true);

        Dokument neu = service.erzeugeFolgebeleg(lieferschein.getBelegnummer());
        assertEquals(lieferschein.getBelegnummer(), neu.getVorgaengerNr());
    }

    @Test
    @DisplayName("DZ-24: 0 % ohne Grund am Produkt wird abgelehnt, ohne eine Nummer zu verbrauchen; mit Grund steht der Hinweis an der Position (A-F-37, GR-01)")
    void dz24GrundFuerNullsteuer() {
        Produkt nachhilfe = produkt("P-000002", "Nachhilfe", "30.00", "0.00");
        produkte.put("P-000002", nachhilfe);
        List<Positionsangabe> positionen = List.of(new Positionsangabe("P-000002", 1));
        assertEquals("Grund für 0 %", assertThrows(ValidierungsException.class,
                () -> service.erstelleRechnung(KUNDE_NR, positionen, LocalDate.now(), null)).getFeldname());

        nachhilfe.setNullsteuergrund(Nullsteuergrund.KLEINUNTERNEHMER);
        Rechnung rechnung = service.erstelleRechnung(KUNDE_NR, positionen, LocalDate.now(), null);

        assertTrue(rechnung.getBelegnummer().endsWith("-000001"));
        Dokumentposition gelesen = repository.findeNachNummer(rechnung.getBelegnummer()).getPositionen().get(0);
        assertEquals(Nullsteuergrund.KLEINUNTERNEHMER, gelesen.getNullsteuergrund());
        assertTrue(gelesen.getSteuerhinweis().contains("§ 19 UStG"));
        Dokumentposition storno = service.storniere(rechnung.getBelegnummer(), true).getPositionen().get(0);
        assertEquals(gelesen.getSteuerhinweis(), storno.getSteuerhinweis());
    }

    @Test
    @DisplayName("DZ-25: Verschiedene Gründe für 0 % oder § 19 UStG neben besteuerten Positionen gehören nicht auf einen Beleg (A-F-37)")
    void dz25UnvereinbareSteuergruende() {
        Produkt klein = produkt("P-000002", "Beratung klein", "30.00", "0.00");
        klein.setNullsteuergrund(Nullsteuergrund.KLEINUNTERNEHMER);
        Produkt unterricht = produkt("P-000003", "Unterricht", "30.00", "0.00");
        unterricht.setNullsteuergrund(Nullsteuergrund.STEUERBEFREIUNG);
        unterricht.setSteuerhinweis("Umsatzsteuerfrei nach § 4 Nr. 21 UStG");
        produkte.put("P-000002", klein);
        produkte.put("P-000003", unterricht);

        assertEquals("Grund für 0 %", assertThrows(ValidierungsException.class, () -> service.berechneSummen(
                List.of(new Positionsangabe("P-000002", 1), new Positionsangabe("P-000003", 1)))).getFeldname());
        assertEquals("Steuersatz", assertThrows(ValidierungsException.class, () -> service.berechneSummen(
                List.of(new Positionsangabe("P-000002", 1), new Positionsangabe(PRODUKT_NR, 1)))).getFeldname());
        assertEquals(new BigDecimal("89.50"), service.berechneSummen(
                List.of(new Positionsangabe("P-000003", 1), new Positionsangabe(PRODUKT_NR, 1))).brutto());
    }

    @Test
    @DisplayName("DZ-26: Positionen vor 3.3 mit 0 % übernehmen den Grund beim Folgebeleg und beim Ändern vom Produkt (A-F-37)")
    void dz26GrundAusDemProdukt() {
        Produkt nachhilfe = produkt("P-000002", "Nachhilfe", "30.00", "0.00");
        produkte.put("P-000002", nachhilfe);
        Angebot alt = new Angebot();
        alt.setBelegnummer("AN-2026-000900");
        alt.setDatum(LocalDate.now());
        alt.setzeKunde(kunde);
        alt.setzePositionen(List.of(new Dokumentposition("P-000002", "Nachhilfe", 1,
                new BigDecimal("30.00"), new BigDecimal("0.00"), "Stück", "C62")));
        repository.speichere(alt);
        List<Positionsangabe> behalten = List.of(new Positionsangabe("P-000002", 1, 0));
        assertThrows(ValidierungsException.class, () -> service.erzeugeFolgebeleg("AN-2026-000900"));
        assertThrows(ValidierungsException.class,
                () -> service.aendere("AN-2026-000900", KUNDE_NR, behalten, null));

        nachhilfe.setNullsteuergrund(Nullsteuergrund.KLEINUNTERNEHMER);

        assertEquals(Nullsteuergrund.KLEINUNTERNEHMER, service.aendere("AN-2026-000900", KUNDE_NR, behalten, null)
                .getPositionen().get(0).getNullsteuergrund());
        alt.setzePositionen(List.of(new Dokumentposition("P-000002", "Nachhilfe", 1,
                new BigDecimal("30.00"), new BigDecimal("0.00"), "Stück", "C62")));
        repository.speichere(alt);
        assertEquals(Nullsteuergrund.KLEINUNTERNEHMER, service.erzeugeFolgebeleg("AN-2026-000900")
                .getPositionen().get(0).getNullsteuergrund());
    }

    @Test
    @DisplayName("DZ-27: Ist das Produkt eines Belegs vor 3.3 inzwischen besteuert, nennt die Ablehnung den Weg zum Folgebeleg (A-F-37)")
    void dz27ProduktInzwischenBesteuert() {
        Produkt nachhilfe = produkt("P-000002", "Nachhilfe", "30.00", "0.19");
        produkte.put("P-000002", nachhilfe);
        Lieferschein alt = new Lieferschein();
        alt.setBelegnummer("LS-2026-000900");
        alt.setDatum(LocalDate.now());
        alt.setzeKunde(kunde);
        alt.setzePositionen(List.of(altePosition()));
        alt.versende();
        repository.speichere(alt);

        ValidierungsException ablehnung = assertThrows(ValidierungsException.class,
                () -> service.erzeugeFolgebeleg("LS-2026-000900"));
        assertTrue(ablehnung.getMessage().contains("vorübergehend 0 %"), ablehnung.getMessage());

        nachhilfe.setSteuersatz(new BigDecimal("0.00"));
        nachhilfe.setNullsteuergrund(Nullsteuergrund.KLEINUNTERNEHMER);
        Dokumentposition position = service.erzeugeFolgebeleg("LS-2026-000900").getPositionen().get(0);
        assertEquals(new BigDecimal("30.00"), position.getEinzelpreisNetto());
        assertEquals(Nullsteuergrund.KLEINUNTERNEHMER, position.getNullsteuergrund());
    }

    @Test
    @DisplayName("DZ-28: Die Stornorechnung zu einer 0-%-Rechnung vor 3.3 übernimmt den Grund vom Produkt; ohne ihn entsteht sie trotzdem (A-F-29, A-F-37)")
    void dz28StornoAlterNullsteuer() {
        Produkt nachhilfe = produkt("P-000002", "Nachhilfe", "30.00", "0.00");
        produkte.put("P-000002", nachhilfe);

        Rechnung ohneGrund = service.storniere(alteRechnung("R-2026-000900").getBelegnummer());
        assertTrue(ohneGrund.istStornorechnung());
        assertNull(ohneGrund.getPositionen().get(0).getNullsteuergrund());

        nachhilfe.setNullsteuergrund(Nullsteuergrund.KLEINUNTERNEHMER);
        Rechnung mitGrund = service.storniere(alteRechnung("R-2026-000950").getBelegnummer());
        assertEquals(Nullsteuergrund.KLEINUNTERNEHMER, mitGrund.getPositionen().get(0).getNullsteuergrund());
        assertEquals(new BigDecimal("-30.00"), mitGrund.getSummeBrutto());
    }

    private Rechnung alteRechnung(String nummer) {
        Rechnung alt = new Rechnung();
        alt.setBelegnummer(nummer);
        alt.setDatum(LocalDate.now());
        alt.setzeKunde(kunde);
        alt.setzeAussteller(TestBelege.FIRMA);
        alt.setzePositionen(List.of(altePosition()));
        alt.setzeStatus(DokumentStatus.OFFEN);
        alt.versende();
        repository.speichere(alt);
        return alt;
    }

    private static Dokumentposition altePosition() {
        return new Dokumentposition("P-000002", "Nachhilfe", 1,
                new BigDecimal("30.00"), new BigDecimal("0.00"), "Stück", "C62");
    }
}
