package de.lucasstrubel.faktura.dokumente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.lucasstrubel.faktura.kunden.JdbcKundenRepository;
import de.lucasstrubel.faktura.kunden.Kunde;
import de.lucasstrubel.faktura.kunden.KundenService;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteDataSource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Empfänger-Snapshot mit Land und USt-IdNr. (A-F-38): Persistenz, PDF und
 * E-Rechnung sowie der Umgang mit Belegen aus der Zeit davor.
 */
class EmpfaengerTest {

    @TempDir
    Path ordner;

    private SQLiteDataSource quelle;

    @BeforeEach
    void setUp() {
        quelle = new SQLiteDataSource();
        quelle.setUrl("jdbc:sqlite:" + ordner.resolve("faktura.db"));
    }

    @Test
    @DisplayName("EMP-01: Der Empfänger übersteht die Rundreise; eine neue Adresse des Kunden ändert den Beleg nicht (C-F-06, A-F-38)")
    void snapshotInDerDatenbank() {
        Flyway.configure().dataSource(quelle).load().migrate();
        JdbcDokumentRepository repository = new JdbcDokumentRepository(new JdbcTemplate(quelle));
        Kunde kunde = wienerKunde();
        Rechnung rechnung = rechnung();
        rechnung.setzeKunde(kunde);
        repository.speichere(rechnung);
        kunde.setLand("CH");
        kunde.setStrasse("Bahnhofstr. 9");

        Dokument gelesen = repository.findeNachNummer(rechnung.getBelegnummer());

        assertEquals(new Empfaenger("Ring 1", "1010", "Wien", "AT", "ATU12345678"), gelesen.getEmpfaenger());
        assertEquals("Ring 1, 1010 Wien, Österreich", gelesen.getKundeAnschrift());
        gelesen.setzeKunde("K-000001", "Muster GmbH", "Weg 1, 68163 Mannheim");
        repository.speichere(gelesen);
        assertNull(repository.findeNachNummer(rechnung.getBelegnummer()).getEmpfaenger());
    }

    @Test
    @DisplayName("EMP-02: E-Rechnung nennt Land (BT-55) und USt-IdNr. (BT-48) des Käufers und besteht die Prüfung (A-F-30, A-F-38)")
    void auslandInDerERechnung() throws IOException {
        Rechnung rechnung = rechnung();
        rechnung.setzeKunde(wienerKunde());

        String kaeufer = kaeufer(exportiereXml(rechnung, null));

        assertTrue(kaeufer.contains("<ram:CountryID>AT</ram:CountryID>"));
        assertTrue(kaeufer.contains("<ram:PostcodeCode>1010</ram:PostcodeCode>"));
        assertTrue(kaeufer.contains("<ram:ID schemeID=\"VA\">ATU12345678</ram:ID>"));

        Kunde athen = new Kunde("Athen AE", "Odos 1", "105 57", "Athen");
        athen.setKundennummer("K-000002");
        athen.setLand("GR");
        athen.setUstIdNr("EL123456789");
        rechnung.setzeKunde(athen);
        assertTrue(kaeufer(exportiereXml(rechnung, null)).contains("<ram:CountryID>GR</ram:CountryID>"));

        Kunde hongkong = new Kunde("Hong Kong Ltd", "Queen's Road 1", null, "Hongkong");
        hongkong.setKundennummer("K-000003");
        hongkong.setLand("HK");
        rechnung.setzeKunde(hongkong);
        assertFalse(kaeufer(exportiereXml(rechnung, null)).contains("PostcodeCode"), "ohne PLZ");
    }

    @Test
    @DisplayName("EMP-03: Ein Beleg vor 3.3 übernimmt das Land des Kunden nur bei unveränderter Anschrift (A-F-38)")
    void altbelegInDerERechnung() throws IOException {
        Rechnung alt = rechnung();
        alt.setzeKunde("K-000001", "Wiener GmbH", "Ring 1, 1010 Wien");
        Kunde kunde = wienerKunde();

        assertTrue(kaeufer(exportiereXml(alt, kunde)).contains("<ram:CountryID>AT</ram:CountryID>"));
        kunde.setStrasse("Neue Gasse 2");
        assertTrue(kaeufer(exportiereXml(alt, kunde)).contains("<ram:CountryID>DE</ram:CountryID>"));
        assertNull(alt.getEmpfaenger(), "der Export ändert den Beleg nicht (GR-02)");
    }

    @Test
    @DisplayName("EMP-04: PDF zeigt das Land in Großbuchstaben als letzte Anschriftzeile und die USt-IdNr. des Kunden (A-F-38)")
    void auslandImPdf() throws IOException {
        Rechnung rechnung = rechnung();
        rechnung.setzeKunde(wienerKunde());
        assertEquals(List.of("Ring 1", "1010 Wien", "ÖSTERREICH"),
                PdfBoxPdfExporter.empfaengerZeilen(rechnung));
        assertTrue(pdfText(rechnung).contains("USt-IdNr. des Kunden: ATU12345678"));

        Kunde inland = new Kunde("Muster GmbH", "Hauptstr. 5, Hinterhaus", "68163", "Mannheim");
        inland.setKundennummer("K-000004");
        rechnung.setzeKunde(inland);
        assertEquals(List.of("Hauptstr. 5, Hinterhaus", "68163 Mannheim"),
                PdfBoxPdfExporter.empfaengerZeilen(rechnung));
        assertFalse(pdfText(rechnung).contains("USt-IdNr. des Kunden"));
    }

    @Test
    @DisplayName("EMP-05: V7 leitet das Land aus einer ausländischen USt-IdNr. ab und lässt Belege unverändert (C-F-21, GR-02)")
    void migrationV7() {
        Flyway.configure().dataSource(quelle).target("6").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(quelle);
        String[][] kunden = {{"K-000001", "DE123456789"}, {"K-000002", null}, {"K-000003", "FR12345678901"},
                {"K-000004", "EL123456789"}, {"K-000005", "XI123456789"}};
        for (String[] kunde : kunden) {
            jdbc.update("INSERT INTO kunde(kundennummer,name,strasse,plz,ort,ust_id_nr)"
                    + " VALUES (?,'Kunde','Weg 1','75001','Ort',?)", kunde[0], kunde[1]);
        }
        jdbc.update("INSERT INTO dokument(belegnummer,typ,datum,kunden_referenz,kunde_name,kunde_anschrift,status,"
                + "summe_netto,summe_steuer,summe_brutto) VALUES ('R-2026-000001','RECHNUNG','2026-10-07',"
                + "'K-000003','Kunde','Weg 1, 75001 Ort','VERSENDET','0','0','0')");

        Flyway.configure().dataSource(quelle).load().migrate();

        JdbcKundenRepository repository = new JdbcKundenRepository(jdbc);
        assertEquals(List.of("DE", "DE", "FR", "GR", "GB"),
                List.of(kunden).stream().map(k -> repository.findeNachNummer(k[0]).getLand()).toList());
        Dokument beleg = new JdbcDokumentRepository(jdbc).findeNachNummer("R-2026-000001");
        assertNull(beleg.getEmpfaenger());
        assertEquals(List.of("Weg 1", "75001 Ort"), PdfBoxPdfExporter.empfaengerZeilen(beleg));
    }

    @Test
    @DisplayName("EMP-06: Ein Kunde ohne PLZ übersteht die Rundreise in der Datenbank (C-F-16)")
    void kundeOhnePlz() {
        Flyway.configure().dataSource(quelle).load().migrate();
        JdbcKundenRepository repository = new JdbcKundenRepository(new JdbcTemplate(quelle));
        Kunde kunde = new Kunde("Hong Kong Ltd", "Queen's Road 1", null, "Hongkong");
        kunde.setKundennummer("K-000003");
        kunde.setLand("HK");
        repository.speichere(kunde);

        assertNull(repository.findeNachNummer("K-000003").getPlz());
        assertEquals("Queen's Road 1, Hongkong", repository.findeNachNummer("K-000003").anschriftOhneLand());
    }

    private static Kunde wienerKunde() {
        Kunde kunde = new Kunde("Wiener GmbH", "Ring 1", "1010", "Wien");
        kunde.setKundennummer("K-000001");
        kunde.setLand("AT");
        kunde.setUstIdNr("ATU12345678");
        return kunde;
    }

    private static Rechnung rechnung() {
        Rechnung rechnung = new Rechnung();
        rechnung.setBelegnummer("R-2026-000001");
        rechnung.setDatum(LocalDate.of(2026, 12, 1));
        rechnung.setLeistungsdatum(LocalDate.of(2026, 12, 1));
        rechnung.setZahlungsziel(LocalDate.of(2026, 12, 15));
        rechnung.setzeAussteller(TestBelege.FIRMA);
        rechnung.setzePositionen(List.of(new Dokumentposition("P-000001", "Beratung", 1,
                new BigDecimal("100.00"), new BigDecimal("0.19"), "Stunde", "HUR")));
        return rechnung;
    }

    private String exportiereXml(Rechnung rechnung, Kunde stammdaten) throws IOException {
        KundenService kunden = new KundenService() {
            @Override
            public Kunde findeKunde(String kundennummer) {
                return stammdaten;
            }

            @Override
            public List<Kunde> suche(String suchbegriff) {
                return List.of();
            }
        };
        Path ziel = ordner.resolve("rechnung.xml");
        new ERechnungExport(null, kunden, new ERechnungsPruefung()).exportiereXml(rechnung, ziel);
        return Files.readString(ziel, StandardCharsets.UTF_8);
    }

    private static String kaeufer(String xml) {
        return xml.substring(xml.indexOf("<ram:BuyerTradeParty>"), xml.indexOf("</ram:BuyerTradeParty>"));
    }

    private String pdfText(Dokument dokument) throws IOException {
        Path ziel = ordner.resolve("beleg.pdf");
        new PdfBoxPdfExporter().exportiere(dokument, ziel);
        try (PDDocument pdf = Loader.loadPDF(ziel.toFile())) {
            return new PDFTextStripper().getText(pdf);
        }
    }

    @Test
    @DisplayName("EMP-07: Nach einer Umfirmierung erhält ein Beleg vor 3.3 das Land, aber nicht die USt-IdNr. des neuen Unternehmens (A-F-38)")
    void umfirmierung() {
        Rechnung alt = rechnung();
        alt.setzeKunde("K-000001", "Wiener e.U.", "Ring 1, 1010 Wien");

        Empfaenger empfaenger = Empfaenger.ermittle(alt, wienerKunde());

        assertEquals("AT", empfaenger.land());
        assertNull(empfaenger.ustIdNr());
    }
}
