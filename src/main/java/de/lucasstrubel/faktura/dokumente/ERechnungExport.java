package de.lucasstrubel.faktura.dokumente;

import de.lucasstrubel.faktura.firma.Firmenprofil;
import de.lucasstrubel.faktura.firma.FirmenprofilService;
import de.lucasstrubel.faktura.gemeinsam.ValidierungsException;
import de.lucasstrubel.faktura.kunden.KundenService;

import org.mustangproject.BankDetails;
import org.mustangproject.Invoice;
import org.mustangproject.Item;
import org.mustangproject.Product;
import org.mustangproject.TradeParty;
import org.mustangproject.ZUGFeRD.Profiles;
import org.mustangproject.ZUGFeRD.ZUGFeRD2PullProvider;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import de.lucasstrubel.faktura.gemeinsam.AtomareDatei;
import de.lucasstrubel.faktura.gemeinsam.Laender;
import de.lucasstrubel.faktura.produkte.Nullsteuergrund;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * E-Rechnung nach EN 16931: erzeugt aus einer {@link Rechnung} das
 * strukturierte CII-XML (ZUGFeRD-Profil EN 16931, Grundlage der
 * E-Rechnungspflicht im B2B-Bereich seit 01.01.2025) mit der
 * Mustang-Bibliothek (A-F-30). Verwendet ausschließlich die im Beleg
 * gespeicherten Snapshots von Kunde und Aussteller (C-F-06, A-F-27, A-F-38);
 * nur Belege ohne solchen Snapshot (Altbestand) greifen auf das aktuelle
 * Firmenprofil und das Land aus den Kundenstammdaten zurück.
 *
 * <p>Eine Stornorechnung wird als korrigierte Rechnung (Dokumentart 384)
 * mit Verweis auf die stornierte Rechnung ausgegeben (A-F-29); eine
 * stornierte Rechnung selbst wird nicht mehr als E-Rechnung ausgestellt.
 */
@Component
public class ERechnungExport {

    private final FirmenprofilService firmenprofilService;
    /** Stammdaten für Belege ohne Empfänger-Snapshot (Altbestand vor v3.3). */
    private final KundenService kundenService;
    private final ERechnungsPruefung pruefung;

    /** Ohne Kundenstammdaten (Tests): Belege ohne Empfänger-Snapshot gelten als inländisch. */
    public ERechnungExport(FirmenprofilService firmenprofilService) {
        this(firmenprofilService, null, new ERechnungsPruefung());
    }

    @Autowired
    public ERechnungExport(FirmenprofilService firmenprofilService, KundenService kundenService,
                           ERechnungsPruefung pruefung) {
        this.firmenprofilService = firmenprofilService;
        this.kundenService = kundenService;
        this.pruefung = pruefung;
    }

    /** Schreibt das EN-16931-XML der Rechnung in die Zieldatei. */
    public void exportiereXml(Rechnung rechnung, Path zielDatei) {
        if (rechnung.getStatus() == DokumentStatus.STORNIERT) {
            throw new ValidierungsException("Beleg", "Die Rechnung " + rechnung.getBelegnummer()
                    + " ist storniert und wird nicht mehr als E-Rechnung ausgestellt.");
        }
        if (rechnung.getBetragssnapshot().berechnungsart() != Berechnungsart.JE_STEUERSATZ) {
            throw new ValidierungsException("Beträge", "Die historischen Beträge können nicht unverändert als EN-16931-XML ausgegeben werden. Der PDF-Export bleibt verfügbar.");
        }
        for (Dokumentposition position : rechnung.getPositionen()) {
            if (position.getEinheitCode() == null) {
                throw new ValidierungsException("Einheit", "Für die Position '" + position.getBezeichnung()
                        + "' ist keine verlässliche XML-Einheit gespeichert. Der PDF-Export bleibt verfügbar.");
            }
            if (position.istNullbesteuert() && position.getNullsteuergrund() == null) {
                throw new ValidierungsException("Grund für 0 %", "Für die Position '" + position.getBezeichnung()
                        + "' mit 0 % Umsatzsteuer ist kein Grund gespeichert, den die E-Rechnung nennen muss "
                        + "(A-F-37). Der PDF-Export bleibt verfügbar.");
            }
        }
        ZUGFeRD2PullProvider provider = new ZUGFeRD2PullProvider();
        provider.setProfile(Profiles.getByName("EN16931"));
        provider.generateXML(baueInvoice(rechnung));
        try {
            byte[] xml = provider.getXML();
            var fehler = pruefung.pruefe(rechnung, xml);
            if (!fehler.isEmpty()) {
                throw new ValidierungsException(fehler.get(0).feld(), "Die E-Rechnung wurde nicht gespeichert: "
                        + fehler.stream().map(ERechnungsPruefung.Fehler::meldung).collect(Collectors.joining("\n")));
            }
            AtomareDatei.schreibe(zielDatei, temp -> Files.write(temp, xml));
        } catch (IOException e) {
            throw new UncheckedIOException("E-Rechnung-Export fehlgeschlagen: " + zielDatei, e);
        }
    }

    private Invoice baueInvoice(Rechnung rechnung) {
        Firmenprofil firma = aussteller(rechnung);
        if (!firma.hatSteuerkennung()) {
            // § 14 Abs. 4 Nr. 2 UStG: ohne Steuernummer oder USt-IdNr. keine Rechnung
            throw new ValidierungsException("Steuernummer",
                    "Für die E-Rechnung ist im Firmenprofil eine Steuernummer oder USt-IdNr. "
                            + "erforderlich (A-F-26).");
        }
        TradeParty verkaeufer = new TradeParty(firma.name(), firma.strasse(),
                firma.plz(), firma.ort(), "DE");
        if (firma.ustIdNr() != null && !firma.ustIdNr().isBlank()) {
            verkaeufer.addVATID(firma.ustIdNr());
        } else {
            // EN 16931 BR-CO-26 verlangt eine Verkäuferkennung (BT-29), Registernummer
            // (BT-30) oder USt-IdNr. (BT-31). Die Steuernummer steht in BT-32 und zählt
            // dafür nicht; ohne USt-IdNr. dient sie deshalb zusätzlich als BT-29 (A-F-30).
            verkaeufer.setID(firma.steuernummer());
        }
        if (firma.steuernummer() != null && !firma.steuernummer().isBlank()) {
            verkaeufer.addTaxID(firma.steuernummer());
        }
        if (firma.iban() != null && !firma.iban().isBlank()) {
            BankDetails bank = new BankDetails(firma.iban().replace(" ", ""));
            if (firma.bic() != null && !firma.bic().isBlank()) {
                bank.setBIC(firma.bic());
            }
            verkaeufer.addBankDetails(bank);
        }

        Invoice invoice = new Invoice()
                .setNumber(rechnung.getBelegnummer())
                .setIssueDate(datum(rechnung.getDatum()))
                .setDueDate(datum(rechnung.getZahlungsziel()))
                .setDeliveryDate(datum(rechnung.getLeistungsdatum() != null
                        ? rechnung.getLeistungsdatum() : rechnung.getDatum()))
                .setSender(verkaeufer)
                .setRecipient(kaeufer(rechnung));
        if (rechnung.istStornorechnung()) {
            invoice.setCorrection(rechnung.getStornoZu());
        }

        for (Dokumentposition position : rechnung.getPositionen()) {
            BigDecimal steuersatzProzent = position.getSteuersatz() == null
                    ? BigDecimal.ZERO
                    : position.getSteuersatz().multiply(new BigDecimal("100"));
            Product produkt = new Product(position.getBezeichnung(), "",
                    position.getEinheitCode(), steuersatzProzent);
            Nullsteuergrund grund = position.getNullsteuergrund();
            if (grund != null) {
                produkt.setTaxCategoryCode(grund.kategorie());
                if (grund.istBefreiung()) {
                    produkt.setTaxExemptionReason(position.getSteuerhinweis());
                }
            }
            invoice.addItem(new Item(produkt,
                    position.getEinzelpreisNetto() == null
                            ? BigDecimal.ZERO : position.getEinzelpreisNetto(),
                    BigDecimal.valueOf(position.getMenge())));
        }
        return invoice;
    }

    private Firmenprofil aussteller(Rechnung rechnung) {
        if (rechnung.getAussteller() != null) {
            return rechnung.getAussteller();
        }
        return firmenprofilService.lade().orElseThrow(() -> new ValidierungsException(
                "Firmenprofil", "Für die E-Rechnung fehlt das Firmenprofil — bitte unter "
                        + "'Einstellungen' hinterlegen."));
    }

    /**
     * Käufer mit Land (BT-55) und USt-IdNr. (BT-48) aus dem
     * Empfänger-Snapshot (A-F-38).
     */
    private TradeParty kaeufer(Rechnung rechnung) {
        Empfaenger empfaenger = Empfaenger.ermittle(rechnung, kundenService == null
                ? null : kundenService.findeKunde(rechnung.getKundenReferenz()));
        TradeParty kaeufer;
        if (empfaenger == null) {
            kaeufer = kaeuferAusText(rechnung);
        } else {
            kaeufer = new TradeParty(rechnung.getKundeName(), empfaenger.strasse(),
                    empfaenger.plz(), empfaenger.ort(), empfaenger.land());
            if (empfaenger.ustIdNr() != null) {
                kaeufer.addVATID(empfaenger.ustIdNr());
            }
        }
        kaeufer.setID(rechnung.getKundenReferenz());
        return kaeufer;
    }

    /**
     * Belege vor v3.3 speichern die Kundenanschrift nur als Text
     * {@code "Straße, PLZ Ort"} (C-F-06); für die E-Rechnung wird sie in
     * ihre Bestandteile zerlegt — an der letzten Trennstelle, damit ein Komma
     * in der Straßenangabe ("Hauptstr. 5, Hinterhaus") nicht die PLZ verschiebt.
     */
    private static TradeParty kaeuferAusText(Rechnung rechnung) {
        String anschrift = rechnung.getKundeAnschrift() == null ? "" : rechnung.getKundeAnschrift();
        String strasse = anschrift;
        String plz = "";
        String ort = "";
        int trenner = anschrift.lastIndexOf(", ");
        if (trenner >= 0) {
            strasse = anschrift.substring(0, trenner);
            String plzOrt = anschrift.substring(trenner + 2).strip();
            int leerzeichen = plzOrt.indexOf(' ');
            if (leerzeichen > 0) {
                plz = plzOrt.substring(0, leerzeichen);
                ort = plzOrt.substring(leerzeichen + 1);
            } else {
                ort = plzOrt;
            }
        }
        return new TradeParty(rechnung.getKundeName(), strasse, plz, ort, Laender.DEUTSCHLAND);
    }

    private static Date datum(LocalDate wert) {
        return wert == null ? null
                : Date.from(wert.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
