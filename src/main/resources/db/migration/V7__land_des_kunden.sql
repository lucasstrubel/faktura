-- Land des Kunden (C-F-21) und Empfänger-Snapshot am Beleg (A-F-38).
--
-- Bisher galt jeder Kunde als deutsch: Die E-Rechnung nannte als Land des
-- Käufers fest "DE" und ließ dessen USt-IdNr. weg, der Brief hatte keine
-- Länderzeile. Beides wird jetzt am Kunden gepflegt.
--
-- Bestandskunden mit ausländischer USt-IdNr. erhalten deren Land. Das ist eine
-- Herleitung, keine Gewissheit, aber näher an der Wahrheit als "DE"; alle
-- übrigen bleiben inländisch. Griechenland führt in der USt-IdNr. "EL" statt
-- "GR", Nordirland "XI" statt "GB".
--
-- Bestehende Belege behalten NULL (GR-02): Ihr Anschriftstext bleibt gültig,
-- und beim Export der E-Rechnung zählt das Land des Kunden nur, solange dessen
-- Anschrift noch dieselbe ist.

ALTER TABLE kunde ADD COLUMN land TEXT NOT NULL DEFAULT 'DE';

UPDATE kunde
   SET land = CASE substr(ust_id_nr, 1, 2)
                  WHEN 'EL' THEN 'GR'
                  WHEN 'XI' THEN 'GB'
                  ELSE substr(ust_id_nr, 1, 2)
              END
 WHERE substr(ust_id_nr, 1, 2) IN
       ('AT', 'BE', 'BG', 'CY', 'CZ', 'DK', 'EE', 'EL', 'ES', 'FI', 'FR', 'HR', 'HU', 'IE',
        'IT', 'LT', 'LU', 'LV', 'MT', 'NL', 'PL', 'PT', 'RO', 'SE', 'SI', 'SK', 'XI');

ALTER TABLE dokument ADD COLUMN kunde_strasse   TEXT;
ALTER TABLE dokument ADD COLUMN kunde_plz       TEXT;
ALTER TABLE dokument ADD COLUMN kunde_ort       TEXT;
ALTER TABLE dokument ADD COLUMN kunde_land      TEXT;
ALTER TABLE dokument ADD COLUMN kunde_ust_id_nr TEXT;
