package de.lucasstrubel.faktura.dokumente;

import de.lucasstrubel.faktura.firma.Firmenprofil;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import org.springframework.jdbc.core.RowCallbackHandler;

/**
 * SQLite-Persistenz der Belege über Spring JDBC (IF-01). Die
 * Jackson-Polymorphie der JSON-Ablage wird als Single-Table-Vererbung mit
 * Diskriminatorspalte {@code typ} abgebildet; Positionen liegen in einer
 * eigenen Tabelle und werden beim Speichern vollständig ersetzt
 * (Beleg und Positionen in einer Transaktion).
 *
 * <p>Beim Laden werden die Felder gesetzt, solange der Beleg im
 * Initialstatus {@code ENTWURF} ist; der persistierte Status wird zuletzt
 * gesetzt, damit die Unveränderlichkeitsprüfung (GR-02, F-24) das
 * Wiederherstellen versendeter oder stornierter Belege nicht blockiert.
 * Deren Summen werden aus der Datenbank übernommen, nicht neu berechnet —
 * ein ausgestellter Betrag bleibt, wie er ausgestellt wurde (GR-02).
 * Fehlende historische Preis- und Summenwerte bleiben unbekannt (IF-01);
 * beim Laden wird keine Berechnung ausgelöst.
 */
@Repository
public class JdbcDokumentRepository implements DokumentRepository {

    private final JdbcTemplate jdbc;

    public JdbcDokumentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public Dokument speichere(Dokument dokument) {
        Rechnung rechnung = dokument instanceof Rechnung r ? r : null;
        Firmenprofil aussteller = dokument.getAussteller();
        Empfaenger empfaenger = dokument.getEmpfaenger();
        jdbc.update("""
                INSERT INTO dokument (belegnummer, typ, datum, kunden_referenz, kunde_name,
                                      kunde_anschrift, status, vorgaenger_nr, summe_netto,
                                      summe_steuer, summe_brutto, gueltig_bis, lieferdatum,
                                      leistungsdatum, zahlungsziel, storniert_am, storniert_von,
                                      bezahlt_am, storno_zu,
                                      aussteller_name, aussteller_strasse, aussteller_plz,
                                      aussteller_ort, aussteller_ust_id_nr, aussteller_steuernummer,
                                      aussteller_telefon, aussteller_e_mail, aussteller_iban,
                                      aussteller_bic, aussteller_bank, kunde_strasse, kunde_plz,
                                      kunde_ort, kunde_land, kunde_ust_id_nr)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (belegnummer) DO UPDATE SET
                    datum = excluded.datum, kunden_referenz = excluded.kunden_referenz,
                    kunde_name = excluded.kunde_name, kunde_anschrift = excluded.kunde_anschrift,
                    status = excluded.status, vorgaenger_nr = excluded.vorgaenger_nr,
                    summe_netto = excluded.summe_netto, summe_steuer = excluded.summe_steuer,
                    summe_brutto = excluded.summe_brutto, gueltig_bis = excluded.gueltig_bis,
                    lieferdatum = excluded.lieferdatum, leistungsdatum = excluded.leistungsdatum,
                    zahlungsziel = excluded.zahlungsziel, storniert_am = excluded.storniert_am,
                    storniert_von = excluded.storniert_von, bezahlt_am = excluded.bezahlt_am,
                    storno_zu = excluded.storno_zu,
                    aussteller_name = excluded.aussteller_name,
                    aussteller_strasse = excluded.aussteller_strasse,
                    aussteller_plz = excluded.aussteller_plz,
                    aussteller_ort = excluded.aussteller_ort,
                    aussteller_ust_id_nr = excluded.aussteller_ust_id_nr,
                    aussteller_steuernummer = excluded.aussteller_steuernummer,
                    aussteller_telefon = excluded.aussteller_telefon,
                    aussteller_e_mail = excluded.aussteller_e_mail,
                    aussteller_iban = excluded.aussteller_iban,
                    aussteller_bic = excluded.aussteller_bic,
                    aussteller_bank = excluded.aussteller_bank,
                    kunde_strasse = excluded.kunde_strasse,
                    kunde_plz = excluded.kunde_plz,
                    kunde_ort = excluded.kunde_ort,
                    kunde_land = excluded.kunde_land,
                    kunde_ust_id_nr = excluded.kunde_ust_id_nr
                """,
                dokument.getBelegnummer(), dokument.belegtyp().name(), text(dokument.getDatum()),
                dokument.getKundenReferenz(), dokument.getKundeName(), dokument.getKundeAnschrift(),
                dokument.getStatus().name(), dokument.getVorgaengerNr(),
                summenText(dokument.getSummeNetto()), summenText(dokument.getSummeSteuer()),
                summenText(dokument.getSummeBrutto()),
                dokument instanceof Angebot angebot ? text(angebot.getGueltigBis()) : null,
                dokument instanceof Lieferschein lieferschein ? text(lieferschein.getLieferdatum()) : null,
                rechnung == null ? null : text(rechnung.getLeistungsdatum()),
                rechnung == null ? null : text(rechnung.getZahlungsziel()),
                text(dokument.getStorniertAm()),
                dokument.getStorniertVon(),
                rechnung == null ? null : text(rechnung.getBezahltAm()),
                rechnung == null ? null : rechnung.getStornoZu(),
                aussteller == null ? null : aussteller.name(),
                aussteller == null ? null : aussteller.strasse(),
                aussteller == null ? null : aussteller.plz(),
                aussteller == null ? null : aussteller.ort(),
                aussteller == null ? null : aussteller.ustIdNr(),
                aussteller == null ? null : aussteller.steuernummer(),
                aussteller == null ? null : aussteller.telefon(),
                aussteller == null ? null : aussteller.eMail(),
                aussteller == null ? null : aussteller.iban(),
                aussteller == null ? null : aussteller.bic(),
                aussteller == null ? null : aussteller.bank(),
                empfaenger == null ? null : empfaenger.strasse(),
                empfaenger == null ? null : empfaenger.plz(),
                empfaenger == null ? null : empfaenger.ort(),
                empfaenger == null ? null : empfaenger.land(),
                empfaenger == null ? null : empfaenger.ustIdNr());

        jdbc.update("DELETE FROM dokumentposition WHERE belegnummer = ?", dokument.getBelegnummer());
        int position = 1;
        for (Dokumentposition p : dokument.getPositionen()) {
            jdbc.update("""
                    INSERT INTO dokumentposition (belegnummer, position, produkt_referenz,
                                                  bezeichnung, menge, einzelpreis_netto, steuersatz, einheit, einheit_code,
                                                  positionssumme_netto, nullsteuergrund, steuerhinweis)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    dokument.getBelegnummer(), position++, p.getProduktReferenz(), p.getBezeichnung(),
                    p.getMenge(), text(p.getEinzelpreisNetto()), text(p.getSteuersatz()), p.getEinheit(), p.getEinheitCode(), text(p.getPositionssummeNetto()),
                    p.getNullsteuergrund() == null ? null : p.getNullsteuergrund().name(), p.getSteuerhinweis());
        }
        Betragssnapshot snapshot = dokument.getBetragssnapshot();
        jdbc.update("UPDATE dokument SET berechnungsart = ? WHERE belegnummer = ?",
                snapshot.berechnungsart().name(), dokument.getBelegnummer());
        jdbc.update("DELETE FROM dokumentsteuer WHERE belegnummer = ?", dokument.getBelegnummer());
        for (Steuerzeile steuer : snapshot.steuerzeilen()) {
            jdbc.update("INSERT INTO dokumentsteuer (belegnummer, steuersatz, netto, steuer) VALUES (?, ?, ?, ?)",
                    dokument.getBelegnummer(), text(steuer.steuersatz().stripTrailingZeros()), text(steuer.netto()), text(steuer.steuer()));
        }
        return dokument;
    }

    @Override
    @Transactional(readOnly = true)
    public Dokument findeNachNummer(String belegnummer) {
        Map<String, List<Dokumentposition>> positionen = ladePositionen(" WHERE belegnummer = ?", belegnummer);
        Map<String, List<Steuerzeile>> steuern = ladeSteuern(" WHERE belegnummer = ?", belegnummer);
        List<Dokument> treffer = jdbc.query(
                "SELECT * FROM dokument WHERE belegnummer = ?",
                (rs, zeilenNr) -> baueDokument(rs, positionen, steuern), belegnummer);
        return treffer.isEmpty() ? null : treffer.get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Dokument> alle() {
        Map<String, List<Dokumentposition>> positionen = ladePositionen("");
        Map<String, List<Steuerzeile>> steuern = ladeSteuern("");
        return jdbc.query("SELECT * FROM dokument ORDER BY belegnummer",
                (rs, zeilenNr) -> baueDokument(rs, positionen, steuern));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Dokument> folgebelege(String belegnummer) {
        String filter = " WHERE belegnummer IN (SELECT belegnummer FROM dokument WHERE vorgaenger_nr = ?)";
        Map<String, List<Dokumentposition>> positionen = ladePositionen(filter, belegnummer);
        Map<String, List<Steuerzeile>> steuern = ladeSteuern(filter, belegnummer);
        return jdbc.query("SELECT * FROM dokument WHERE vorgaenger_nr = ? ORDER BY belegnummer",
                (rs, zeilenNr) -> baueDokument(rs, positionen, steuern), belegnummer);
    }

    @Override
    public int anzahlFuerKunde(String kundennummer) {
        Integer anzahl = jdbc.queryForObject("SELECT COUNT(*) FROM dokument WHERE kunden_referenz = ?", Integer.class, kundennummer);
        return anzahl == null ? 0 : anzahl;
    }

    @Override
    public boolean istProduktReferenziert(String produktnummer) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM dokumentposition WHERE produkt_referenz = ?)",
                Boolean.class, produktnummer));
    }

    /** Stellt den Beleg samt Positionen wieder her; Status zuletzt (GR-02). */
    private Dokument baueDokument(ResultSet rs, Map<String, List<Dokumentposition>> positionen,
                                  Map<String, List<Steuerzeile>> steuern) throws SQLException {
        String belegnummer = rs.getString("belegnummer");
        Dokument dokument = switch (Belegtyp.valueOf(rs.getString("typ"))) {
            case ANGEBOT -> {
                Angebot angebot = new Angebot();
                angebot.setGueltigBis(datum(rs.getString("gueltig_bis")));
                yield angebot;
            }
            case AUFTRAGSBESTAETIGUNG -> new Auftragsbestaetigung();
            case LIEFERSCHEIN -> {
                Lieferschein lieferschein = new Lieferschein();
                lieferschein.setLieferdatum(datum(rs.getString("lieferdatum")));
                yield lieferschein;
            }
            case RECHNUNG -> {
                Rechnung rechnung = new Rechnung();
                rechnung.setLeistungsdatum(datum(rs.getString("leistungsdatum")));
                rechnung.setZahlungsziel(datum(rs.getString("zahlungsziel")));
                yield rechnung;
            }
        };
        dokument.setBelegnummer(belegnummer);
        dokument.setDatum(datum(rs.getString("datum")));
        dokument.setzeKunde(rs.getString("kunden_referenz"), rs.getString("kunde_name"),
                rs.getString("kunde_anschrift"));
        dokument.setzeEmpfaenger(empfaenger(rs));
        dokument.setzeAussteller(aussteller(rs));
        dokument.setVorgaengerNr(rs.getString("vorgaenger_nr"));
        dokument.stellePositionenWiederHer(positionen.getOrDefault(belegnummer, List.of()));
        if (dokument instanceof Rechnung rechnung) {
            rechnung.setStornoZu(rs.getString("storno_zu"));
        }

        DokumentStatus status = DokumentStatus.valueOf(rs.getString("status"));
        String art = rs.getString("berechnungsart");
        BigDecimal netto = betragOderNull(rs.getString("summe_netto"));
        BigDecimal steuer = betragOderNull(rs.getString("summe_steuer"));
        BigDecimal brutto = betragOderNull(rs.getString("summe_brutto"));
        dokument.stelleBetragssnapshotWiederHer(art == null
                ? Betragssnapshot.ausAltbestand(dokument.getPositionen(), netto, steuer, brutto)
                : new Betragssnapshot(netto, steuer, brutto, steuern.getOrDefault(belegnummer, List.of()), Berechnungsart.valueOf(art)));
        LocalDate bezahltAm = datum(rs.getString("bezahlt_am"));
        if (status == DokumentStatus.STORNIERT) {
            dokument.kennzeichneAlsStorniert(datum(rs.getString("storniert_am")), rs.getString("storniert_von"));
        } else {
            dokument.setzeStatus(status);
            if (bezahltAm != null && dokument instanceof Rechnung rechnung) {
                rechnung.markiereBezahlt(bezahltAm);
            }
        }
        return dokument;
    }

    /** Aussteller-Snapshot; Belege vor v3.0 haben keinen (A-F-27). */
    private static Firmenprofil aussteller(ResultSet rs) throws SQLException {
        String name = rs.getString("aussteller_name");
        if (name == null) {
            return null;
        }
        return new Firmenprofil(name, rs.getString("aussteller_strasse"),
                rs.getString("aussteller_plz"), rs.getString("aussteller_ort"),
                rs.getString("aussteller_ust_id_nr"), rs.getString("aussteller_steuernummer"),
                rs.getString("aussteller_telefon"), rs.getString("aussteller_e_mail"),
                rs.getString("aussteller_iban"), rs.getString("aussteller_bic"),
                rs.getString("aussteller_bank"));
    }

    /** Empfänger-Snapshot; Belege vor v3.3 haben keinen (A-F-38). */
    private static Empfaenger empfaenger(ResultSet rs) throws SQLException {
        String land = rs.getString("kunde_land");
        return land == null ? null : new Empfaenger(rs.getString("kunde_strasse"),
                rs.getString("kunde_plz"), rs.getString("kunde_ort"), land,
                rs.getString("kunde_ust_id_nr"));
    }

    private Map<String, List<Dokumentposition>> ladePositionen(String filter, Object... argumente) {
        Map<String, List<Dokumentposition>> ergebnis = new HashMap<>();
        jdbc.query("SELECT * FROM dokumentposition" + filter + " ORDER BY belegnummer, position",
                (RowCallbackHandler) rs -> ergebnis
                        .computeIfAbsent(rs.getString("belegnummer"), n -> new ArrayList<>())
                        .add(Dokumentposition.wiederhergestellt(rs.getString("produkt_referenz"), rs.getString("bezeichnung"),
                                rs.getInt("menge"), betragOderNull(rs.getString("einzelpreis_netto")),
                                betragOderNull(rs.getString("steuersatz")), rs.getString("einheit"), rs.getString("einheit_code"),
                                betragOderNull(rs.getString("positionssumme_netto")))
                                .mitNullsteuergrund(nullsteuergrund(rs), rs.getString("steuerhinweis"))), argumente);
        return ergebnis;
    }

    private static Nullsteuergrund nullsteuergrund(ResultSet rs) throws SQLException {
        String grund = rs.getString("nullsteuergrund");
        return grund == null ? null : Nullsteuergrund.valueOf(grund);
    }

    private Map<String, List<Steuerzeile>> ladeSteuern(String filter, Object... argumente) {
        Map<String, List<Steuerzeile>> ergebnis = new HashMap<>();
        jdbc.query("SELECT * FROM dokumentsteuer" + filter,
                (RowCallbackHandler) rs -> ergebnis
                        .computeIfAbsent(rs.getString("belegnummer"), n -> new ArrayList<>())
                        .add(new Steuerzeile(new BigDecimal(rs.getString("steuersatz")),
                                new BigDecimal(rs.getString("netto")), new BigDecimal(rs.getString("steuer")))), argumente);
        ergebnis.values().forEach(zeilen -> zeilen.sort(Comparator.comparing(Steuerzeile::steuersatz)));
        return ergebnis;
    }

    private static String text(LocalDate datum) {
        return datum == null ? null : datum.toString();
    }

    private static String text(BigDecimal betrag) {
        return betrag == null ? null : betrag.toPlainString();
    }

    private static LocalDate datum(String wert) {
        return wert == null ? null : LocalDate.parse(wert);
    }

    private static BigDecimal betragOderNull(String wert) {
        return wert == null || wert.isBlank() ? null : new BigDecimal(wert);
    }

    /** Leerer TEXT erhält unbekannte JSON-Summen trotz historischem NOT NULL. */
    private static String summenText(BigDecimal wert) {
        return wert == null ? "" : wert.toPlainString();
    }
}
