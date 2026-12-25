package de.lucasstrubel.faktura.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.lucasstrubel.faktura.dokumente.Angebot;
import de.lucasstrubel.faktura.dokumente.Belegtyp;
import de.lucasstrubel.faktura.dokumente.Dokument;
import de.lucasstrubel.faktura.dokumente.DokumentStatus;
import de.lucasstrubel.faktura.dokumente.EinfacherBelegnummernGenerator;
import de.lucasstrubel.faktura.dokumente.JsonDokumentRepository;
import de.lucasstrubel.faktura.dokumente.Lieferschein;
import de.lucasstrubel.faktura.dokumente.StandardDokumentService;
import de.lucasstrubel.faktura.dokumente.TestBelege;
import de.lucasstrubel.faktura.firma.Firmenprofil;
import de.lucasstrubel.faktura.firma.FirmenprofilService;
import de.lucasstrubel.faktura.kunden.Kunde;
import de.lucasstrubel.faktura.kunden.KundenService;
import de.lucasstrubel.faktura.produkte.Produkt;
import de.lucasstrubel.faktura.produkte.ProduktService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Belegmaske ohne Oberfläche: Erstellen und Ändern der Vorstufen einer Rechnung (D-F-29). */
class BelegErfassungTest {

    @TempDir
    Path ordner;

    private JsonDokumentRepository repository;
    private StandardDokumentService service;
    private Produkt produkt;

    @BeforeEach
    void setUp() {
        repository = new JsonDokumentRepository(ordner.resolve("dokumente.json"));
        Kunde kunde = new Kunde("Muster GmbH", "Hauptstr. 1", "68163", "Mannheim");
        kunde.setKundennummer("K-000001");
        KundenService kunden = new KundenService() {
            @Override
            public Kunde findeKunde(String kundennummer) {
                return kunde.getKundennummer().equals(kundennummer) ? kunde : null;
            }

            @Override
            public List<Kunde> suche(String suchbegriff) {
                return List.of(kunde);
            }
        };
        produkt = new Produkt("Beratung", new BigDecimal("80.00"), new BigDecimal("0.19"));
        produkt.setProduktnummer("P-000001");
        ProduktService produkte = new ProduktService() {
            @Override
            public Produkt findeProdukt(String produktnummer) {
                return produkt.getProduktnummer().equals(produktnummer) ? produkt : null;
            }

            @Override
            public List<Produkt> suche(String suchbegriff) {
                return List.of(produkt);
            }
        };
        FirmenprofilService firma = new FirmenprofilService(null) {
            @Override
            public Optional<Firmenprofil> lade() {
                return Optional.of(TestBelege.FIRMA);
            }
        };
        service = new StandardDokumentService(repository, new EinfacherBelegnummernGenerator(),
                kunden, produkte, firma, (dokument, ziel) -> { }, ereignis -> { });
    }

    @Test
    @DisplayName("BE-01: Neuer Beleg je Belegtyp mit Erfolgsmeldung; ohne Kunden bleibt die Eingabe erhalten (BA-09 bis BA-11)")
    void neuerBeleg() {
        for (Belegtyp typ : List.of(Belegtyp.ANGEBOT, Belegtyp.AUFTRAGSBESTAETIGUNG, Belegtyp.LIEFERSCHEIN)) {
            BelegErfassung erfassung = new BelegErfassung(service, null);
            assertFalse(erfassung.hatUngespeicherteEingaben());
            assertNull(erfassung.datumsvorgabe());
            erfassung.fuegeHinzu(produkt, 2);

            Meldung ohneKunde = erfassung.speichere(typ, null, null);
            assertEquals("Kunde", ohneKunde.feldname());
            assertTrue(erfassung.hatUngespeicherteEingaben());

            Meldung meldung = erfassung.speichere(typ, "K-000001", null);
            assertEquals(MeldungsTyp.ERFOLG, meldung.typ());
            assertTrue(meldung.text().endsWith(" wurde erstellt."));
            assertFalse(erfassung.hatUngespeicherteEingaben());
        }
        assertEquals(3, repository.alle().size());
        assertEquals(MeldungsTyp.FEHLER, new BelegErfassung(service, null)
                .speichere(Belegtyp.RECHNUNG, "K-000001", null).typ());
    }

    @Test
    @DisplayName("BE-02: Entwurf ändern — Menge ändern, Position entfernen und ergänzen; behaltene Preise bleiben sichtbar (A-F-35, D-F-29)")
    void entwurfAendern() {
        BelegErfassung neu = new BelegErfassung(service, null);
        neu.fuegeHinzu(produkt, 1);
        neu.fuegeHinzu(produkt, 2);
        neu.speichere(Belegtyp.ANGEBOT, "K-000001", LocalDate.now().plusDays(10));
        Dokument angebot = repository.alle().get(0);
        produkt.setEinzelpreisNetto(new BigDecimal("90.00"));

        BelegErfassung aenderung = new BelegErfassung(service, angebot);
        assertTrue(aenderung.istBearbeitung());
        assertTrue(aenderung.kundeWaehlbar());
        assertEquals(LocalDate.now().plusDays(10), aenderung.datumsvorgabe());
        assertEquals(2, aenderung.menge(1));
        aenderung.entferne(0);
        aenderung.aendereMenge(0, 5);
        aenderung.fuegeHinzu(produkt, 1);
        assertEquals(List.of("5 x Beratung (P-000001) zu " + TabellenFormat.betrag(new BigDecimal("80.00")),
                "1 x Beratung (P-000001) zu " + TabellenFormat.betrag(new BigDecimal("90.00"))),
                aenderung.positionen());

        Meldung meldung = aenderung.speichere(Belegtyp.ANGEBOT, "K-000001", null);

        assertEquals("Angebot " + angebot.getBelegnummer() + " wurde geändert.", meldung.text());
        Angebot gelesen = (Angebot) repository.findeNachNummer(angebot.getBelegnummer());
        assertEquals(new BigDecimal("490.00"), gelesen.getSummeNetto());
    }

    @Test
    @DisplayName("BE-03: Der Kunde eines Folgebelegs ist fest; das Lieferdatum ist vorbelegt (GR-05, D-F-29)")
    void folgebelegAendern() {
        BelegErfassung neu = new BelegErfassung(service, null);
        neu.fuegeHinzu(produkt, 1);
        neu.speichere(Belegtyp.AUFTRAGSBESTAETIGUNG, "K-000001", null);
        Lieferschein lieferschein = (Lieferschein) service.erzeugeFolgebeleg(
                repository.alle().get(0).getBelegnummer());

        BelegErfassung aenderung = new BelegErfassung(service, lieferschein);

        assertFalse(aenderung.kundeWaehlbar());
        assertEquals(lieferschein.getLieferdatum(), aenderung.datumsvorgabe());
        aenderung.merkeAenderung();
        assertTrue(aenderung.hatUngespeicherteEingaben());
    }

    @Test
    @DisplayName("BE-04: Stornieren einer Vorstufe nur nach Bestätigung; die Rückfrage nennt Beleg und Folge (A-F-36, D-F-30)")
    void vorstufeStornieren() {
        BelegErfassung neu = new BelegErfassung(service, null);
        neu.fuegeHinzu(produkt, 1);
        neu.speichere(Belegtyp.ANGEBOT, "K-000001", null);
        Dokument angebot = repository.alle().get(0);
        DokumentListenController controller = new DokumentListenController(service);

        assertTrue(DokumentListenController.rueckfrageRueckzug(angebot)
                .startsWith("Angebot " + angebot.getBelegnummer() + " für Muster GmbH wirklich stornieren?"));
        assertNull(controller.zieheZurueck(angebot, false));
        service.versende(angebot.getBelegnummer());
        assertTrue(DokumentListenController.rueckfrageRueckzug(
                repository.findeNachNummer(angebot.getBelegnummer())).contains("Kunde hat ihn bereits"));

        assertEquals(MeldungsTyp.ERFOLG, controller.zieheZurueck(angebot, true).typ());
        assertEquals(DokumentStatus.STORNIERT,
                repository.findeNachNummer(angebot.getBelegnummer()).getStatus());
        assertEquals(MeldungsTyp.FEHLER, controller.zieheZurueck(angebot, true).typ());
    }
}
