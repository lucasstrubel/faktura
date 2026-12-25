package de.lucasstrubel.faktura.dokumente;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteDataSource;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rundreise-Tests der SQLite-Belegpersistenz (IF-01): Polymorphie über die
 * Diskriminatorspalte, Positionslisten, BigDecimal-Beträge ohne Verlust und
 * Wiederherstellung unveränderlicher Belege (GR-02).
 */
class JdbcDokumentRepositoryTest {

    @TempDir
    Path tempDir;

    private JdbcDokumentRepository repository;
    private SQLiteDataSource dataSource;

    @BeforeEach
    void setUp() {
        dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + tempDir.resolve("test.db"));
        Flyway.configure().dataSource(dataSource).load().migrate();
        repository = new JdbcDokumentRepository(new JdbcTemplate(dataSource));
    }

    private static Rechnung rechnung(String nummer) {
        Rechnung rechnung = new Rechnung();
        rechnung.setBelegnummer(nummer);
        rechnung.setDatum(LocalDate.of(2026, 6, 9));
        rechnung.setzeKunde("K-000017", "Muster GmbH", "Hauptstr. 1, 68163 Mannheim");
        rechnung.setLeistungsdatum(LocalDate.of(2026, 6, 8));
        rechnung.setZahlungsziel(LocalDate.of(2026, 6, 23));
        rechnung.setzePositionen(List.of(
                new Dokumentposition("P-000042", "Beratungsstunde", 2,
                        new BigDecimal("80.00"), new BigDecimal("0.19")),
                new Dokumentposition("P-000043", "Fahrtkosten", 1,
                        new BigDecimal("40.00"), new BigDecimal("0.19"))));
        return rechnung;
    }

    @Test
    @DisplayName("JDB-01: Rechnung mit Positionen wird verlustfrei gespeichert und geladen")
    void rechnungRundreise() {
        repository.speichere(rechnung("R-2026-000124"));

        Rechnung geladen = (Rechnung) repository.findeNachNummer("R-2026-000124");
        assertEquals("R-2026-000124", geladen.getBelegnummer());
        assertEquals("Muster GmbH", geladen.getKundeName());
        assertEquals(LocalDate.of(2026, 6, 23), geladen.getZahlungsziel());
        assertEquals(2, geladen.getPositionen().size());
        assertEquals(new BigDecimal("200.00"), geladen.getSummeNetto());
        assertEquals(new BigDecimal("38.00"), geladen.getSummeSteuer());
        assertEquals(new BigDecimal("238.00"), geladen.getSummeBrutto());
        assertEquals(new BigDecimal("80.00"), geladen.getPositionen().get(0).getEinzelpreisNetto());
    }

    @Test
    @DisplayName("JDB-02: versendete Rechnung bleibt nach dem Laden unveränderlich (GR-02)")
    void versendeteRechnungBleibtUnveraenderlich() {
        Rechnung rechnung = rechnung("R-2026-000125");
        rechnung.setzeStatus(DokumentStatus.OFFEN);
        rechnung.versende();
        repository.speichere(rechnung);

        Dokument geladen = repository.findeNachNummer("R-2026-000125");
        assertEquals(DokumentStatus.VERSENDET, geladen.getStatus());
        assertThrows(IllegalStateException.class,
                () -> geladen.setzeKunde("K-000001", "Anders", "Anderswo"));
    }

    @Test
    @DisplayName("JDB-03: stornierte Rechnung behält Stornodatum und -benutzer (BA-14)")
    void stornierteRechnungBehaeltProtokoll() {
        Rechnung rechnung = rechnung("R-2026-000126");
        rechnung.setzeStatus(DokumentStatus.OFFEN);
        rechnung.storniere(LocalDate.of(2026, 7, 1), "Anwender");
        repository.speichere(rechnung);

        Rechnung geladen = (Rechnung) repository.findeNachNummer("R-2026-000126");
        assertEquals(DokumentStatus.STORNIERT, geladen.getStatus());
        assertEquals(LocalDate.of(2026, 7, 1), geladen.getStorniertAm());
        assertEquals("Anwender", geladen.getStorniertVon());
    }

    @Test
    @DisplayName("JDB-04: alle vier Belegtypen werden über den Diskriminator korrekt geladen")
    void polymorphieUeberDiskriminator() {
        Angebot angebot = new Angebot();
        angebot.setBelegnummer("AN-2026-000001");
        angebot.setDatum(LocalDate.of(2026, 6, 1));
        angebot.setzeKunde("K-000017", "Muster GmbH", "Hauptstr. 1, 68163 Mannheim");
        angebot.setGueltigBis(LocalDate.of(2026, 7, 1));
        angebot.setzePositionen(List.of(new Dokumentposition("P-000042", "Beratung", 1,
                new BigDecimal("80.00"), new BigDecimal("0.19"))));
        repository.speichere(angebot);

        Lieferschein lieferschein = new Lieferschein();
        lieferschein.setBelegnummer("LS-2026-000001");
        lieferschein.setDatum(LocalDate.of(2026, 6, 2));
        lieferschein.setzeKunde("K-000017", "Muster GmbH", "Hauptstr. 1, 68163 Mannheim");
        lieferschein.setLieferdatum(LocalDate.of(2026, 6, 3));
        lieferschein.setzePositionen(List.of(new Dokumentposition("P-000042", "Beratung", 1,
                new BigDecimal("80.00"), new BigDecimal("0.19"))));
        repository.speichere(lieferschein);

        List<Dokument> alle = repository.alle();
        assertEquals(2, alle.size());
        assertTrue(alle.get(0) instanceof Angebot geladenesAngebot
                && LocalDate.of(2026, 7, 1).equals(geladenesAngebot.getGueltigBis()));
        assertTrue(alle.get(1) instanceof Lieferschein geladenerLieferschein
                && LocalDate.of(2026, 6, 3).equals(geladenerLieferschein.getLieferdatum()));
    }

    @Test
    @DisplayName("JDB-05: unbekannte Belegnummer liefert null; Speichern aktualisiert per Upsert")
    void unbekannteNummerUndUpsert() {
        assertNull(repository.findeNachNummer("R-9999-000001"));

        Rechnung rechnung = rechnung("R-2026-000127");
        repository.speichere(rechnung);
        rechnung.setzePositionen(List.of(new Dokumentposition("P-000042", "Beratungsstunde", 5,
                new BigDecimal("80.00"), new BigDecimal("0.19"))));
        repository.speichere(rechnung);

        Dokument geladen = repository.findeNachNummer("R-2026-000127");
        assertEquals(1, geladen.getPositionen().size());
        assertEquals(new BigDecimal("400.00"), geladen.getSummeNetto());
    }

    @Test
    @DisplayName("JDB-06: Aussteller-Snapshot, Zahlungseingang und Stornoverweis überstehen die Rundreise (A-F-27 bis A-F-29)")
    void neueFelderRundreise() {
        Rechnung rechnung = rechnung("R-2026-000130");
        rechnung.setzeAussteller(TestBelege.FIRMA);
        rechnung.setzeStatus(DokumentStatus.OFFEN);
        rechnung.versende();
        rechnung.markiereBezahlt(LocalDate.of(2026, 6, 30));
        repository.speichere(rechnung);

        Rechnung storno = rechnung("R-2026-000132");
        storno.setStornoZu("R-2026-000100");
        storno.setzeStatus(DokumentStatus.OFFEN);
        repository.speichere(storno);

        Rechnung geladen = (Rechnung) repository.findeNachNummer("R-2026-000130");
        assertEquals(TestBelege.FIRMA, geladen.getAussteller());
        assertEquals(LocalDate.of(2026, 6, 30), geladen.getBezahltAm());
        assertEquals(DokumentStatus.VERSENDET, geladen.getStatus());
        assertEquals("R-2026-000100",
                ((Rechnung) repository.findeNachNummer("R-2026-000132")).getStornoZu());
    }

    @Test
    @DisplayName("JDB-07: Versendete Belege behalten ihre gespeicherten Summen, auch wenn die Rechenregel sich ändert (GR-02)")
    void gespeicherteSummenBleiben() {
        Rechnung rechnung = rechnung("R-2026-000131");
        rechnung.setzeStatus(DokumentStatus.OFFEN);
        rechnung.versende();
        repository.speichere(rechnung);
        // Ausgestellt unter einer älteren Rundungsregel: 1 Cent abweichend gespeichert
        new JdbcTemplate(dataSource).update(
                "UPDATE dokument SET summe_steuer = '38.01', summe_brutto = '238.01' WHERE belegnummer = ?",
                "R-2026-000131");

        Dokument geladen = repository.findeNachNummer("R-2026-000131");
        assertEquals(new BigDecimal("38.01"), geladen.getSummeSteuer());
        assertEquals(new BigDecimal("238.01"), geladen.getSummeBrutto());
    }

    @Test
    @DisplayName("JDB-08: Folgebelege werden mit Positionen und Status über die Rückreferenz gefunden (GR-05, A-F-34)")
    void folgebelegeUeberRueckreferenz() {
        Rechnung storniert = rechnung("R-2026-000200");
        storniert.setVorgaengerNr("LS-2026-000009");
        storniert.setzeStatus(DokumentStatus.OFFEN);
        storniert.storniere(LocalDate.of(2026, 7, 1), "Anwender");
        repository.speichere(storniert);
        Rechnung gueltig = rechnung("R-2026-000201");
        gueltig.setVorgaengerNr("LS-2026-000009");
        repository.speichere(gueltig);
        repository.speichere(rechnung("R-2026-000202"));

        List<Dokument> folgebelege = repository.folgebelege("LS-2026-000009");

        assertEquals(List.of("R-2026-000200", "R-2026-000201"),
                folgebelege.stream().map(Dokument::getBelegnummer).toList());
        assertEquals(DokumentStatus.STORNIERT, folgebelege.get(0).getStatus());
        assertEquals(2, folgebelege.get(1).getPositionen().size());
        assertEquals(1, folgebelege.get(1).steueraufschluesselung().size());
    }

    @Test
    @DisplayName("JDB-09: Ein storniertes Angebot behält Inhalt, Stornodatum und -benutzer (A-F-36, BA-14)")
    void storniertesAngebot() {
        Angebot angebot = new Angebot();
        angebot.setBelegnummer("AN-2026-000009");
        angebot.setDatum(LocalDate.of(2026, 6, 9));
        angebot.setGueltigBis(LocalDate.of(2026, 7, 9));
        angebot.setzeKunde("K-000017", "Muster GmbH", "Hauptstr. 1, 68163 Mannheim");
        angebot.setzePositionen(List.of(new Dokumentposition("P-000042", "Beratungsstunde", 2,
                new BigDecimal("80.00"), new BigDecimal("0.19"))));
        angebot.versende();
        angebot.storniere(LocalDate.of(2026, 6, 10), "Anwender");
        repository.speichere(angebot);

        Angebot gelesen = (Angebot) repository.findeNachNummer("AN-2026-000009");

        assertEquals(DokumentStatus.STORNIERT, gelesen.getStatus());
        assertEquals(LocalDate.of(2026, 6, 10), gelesen.getStorniertAm());
        assertEquals("Anwender", gelesen.getStorniertVon());
        assertEquals(LocalDate.of(2026, 7, 9), gelesen.getGueltigBis());
        assertEquals(new BigDecimal("190.40"), gelesen.getSummeBrutto());
    }

    @Test
    @DisplayName("JDB-10: Der Grund für 0 % Umsatzsteuer übersteht die Rundreise; ohne Angabe bleibt er unbekannt (A-F-37)")
    void grundFuerNullsteuer() {
        Rechnung rechnung = rechnung("R-2026-000010");
        rechnung.setzePositionen(List.of(
                new Dokumentposition("P-000001", "Unterricht", 1, new BigDecimal("30.00"), new BigDecimal("0.00"))
                        .mitNullsteuergrund(Nullsteuergrund.STEUERBEFREIUNG, "Umsatzsteuerfrei nach § 4 Nr. 21 UStG"),
                new Dokumentposition("P-000002", "Alt", 1, new BigDecimal("30.00"), new BigDecimal("0.00"))));
        repository.speichere(rechnung);

        List<Dokumentposition> gelesen = repository.findeNachNummer("R-2026-000010").getPositionen();

        assertEquals(Nullsteuergrund.STEUERBEFREIUNG, gelesen.get(0).getNullsteuergrund());
        assertEquals("Umsatzsteuerfrei nach § 4 Nr. 21 UStG", gelesen.get(0).getSteuerhinweis());
        assertNull(gelesen.get(1).getNullsteuergrund());
        assertNull(gelesen.get(1).getSteuerhinweis());
    }
}
