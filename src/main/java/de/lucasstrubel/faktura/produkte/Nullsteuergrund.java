package de.lucasstrubel.faktura.produkte;

/**
 * Warum auf eine Leistung 0 % Umsatzsteuer entfallen (B-F-16, A-F-37). Der
 * Beleg muss auf eine Steuerbefreiung hinweisen (§ 14 Abs. 4 Nr. 8 UStG), und
 * die E-Rechnung unterscheidet befreite Umsätze (Kategorie E) von solchen mit
 * einem Steuersatz von 0 % (Kategorie Z).
 */
public enum Nullsteuergrund {

    /** § 34a Satz 1 Nr. 5 UStDV verlangt den Hinweis auf die Steuerbefreiung für Kleinunternehmer. */
    KLEINUNTERNEHMER("Kleinunternehmer (§ 19 UStG)", "E",
            "Umsatzsteuerfrei: Es gilt die Steuerbefreiung für Kleinunternehmer (§ 19 UStG)."),

    /** Befreiungen wie § 4 UStG haben je Umsatzart eine eigene Vorschrift; den Hinweis gibt der Anwender an. */
    STEUERBEFREIUNG("Steuerfreie Leistung (z. B. § 4 UStG)", "E", null),

    /** Keine Befreiung, sondern ein Steuersatz: Photovoltaikanlagen seit 2023. */
    NULLSTEUERSATZ("Nullsteuersatz Photovoltaik (§ 12 Abs. 3 UStG)", "Z",
            "Steuersatz 0 % nach § 12 Abs. 3 UStG (Photovoltaikanlage).");

    private final String anzeigename;
    private final String kategorie;
    private final String standardhinweis;

    Nullsteuergrund(String anzeigename, String kategorie, String standardhinweis) {
        this.anzeigename = anzeigename;
        this.kategorie = kategorie;
        this.standardhinweis = standardhinweis;
    }

    public String anzeigename() {
        return anzeigename;
    }

    /** Umsatzsteuerkategorie der E-Rechnung (EN 16931, BT-118 und BT-151). */
    public String kategorie() {
        return kategorie;
    }

    /** Befreite Umsätze tragen in der E-Rechnung einen Grund (BT-120), ein Steuersatz von 0 % nicht. */
    public boolean istBefreiung() {
        return "E".equals(kategorie);
    }

    /** Ob der Anwender den Hinweistext selbst angibt. */
    public boolean brauchtEigenenHinweis() {
        return standardhinweis == null;
    }

    /** Hinweistext für den Beleg: der feste Text dieses Grundes oder der angegebene. */
    public String hinweis(String eigener) {
        return standardhinweis != null ? standardhinweis : eigener;
    }
}
