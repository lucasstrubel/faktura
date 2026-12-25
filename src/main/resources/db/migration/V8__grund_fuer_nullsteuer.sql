-- Grund für 0 % Umsatzsteuer (B-F-16, A-F-37).
--
-- Bisher genügte der Steuersatz 0 %. Auf dem Beleg fehlte damit der Hinweis,
-- den § 14 Abs. 4 Nr. 8 UStG bei einer Steuerbefreiung verlangt, und die
-- E-Rechnung führte auch befreite Umsätze als Nullsteuersatz.
--
-- Der Grund lässt sich aus dem Bestand nicht herleiten: Produkte mit 0 % und
-- vorhandene Belege behalten NULL. Neue Belege entstehen erst wieder, wenn der
-- Grund am Produkt steht; bestehende Belege ändern sich nicht (GR-02).

ALTER TABLE produkt ADD COLUMN nullsteuergrund TEXT;
ALTER TABLE produkt ADD COLUMN steuerhinweis   TEXT;

ALTER TABLE dokumentposition ADD COLUMN nullsteuergrund TEXT;
ALTER TABLE dokumentposition ADD COLUMN steuerhinweis   TEXT;
