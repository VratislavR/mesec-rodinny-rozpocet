# Dizajn appky Mešec

## Zdroje
- **anitaklimkova.sk**: rodinný rozpočet, kalkulačky bývania, auta, finančného zdravia a dôchodkovej renty. Z webu sme prevzali farby, typografiu, tvar tlačidiel, vzorce a predvolené hodnoty kalkulačiek. Texty sú prepísané, nie skopírované.
- **Šablóna rodinného rozpočtu (Excel)**: štruktúra kategórií a skupín 10/20/30/40 a rezerva vo výške 6 mesačných výdavkov. Hodnoty zo šablóny sa do appky nedostali.
- **Prehľad výdavkov bankovej appky**: rozdiel v strede, výdavky a príjmy vedľa seba, pilulky mesiacov, koláčový graf s percentami, záložky Kategórie / Transakcie, riadok kategórie s farebným písmenom, sumou, počtom a šípkou, takmer čierny tmavý režim.
- Výskum k exportom: správcovia rozpočtov a Excel. CSV pre slovenský Excel a Power Query, JSON ako úplná záloha.

## Tokeny (`ui/theme/`)
| Token | Svetlý | Tmavý | Použitie |
|---|---|---|---|
| Forest | `#013220` | `#00170E` (vrch hlavičky) | hlavička, primárna farba |
| Emerald | `#026440` | Forest | spodok hlavičky, príjmy |
| Gold | `#C99D49` | `#C99D49` | akcent: vybraný mesiac, tlačidlo pridania, rezerva |
| Výdavky | `#B3261E` | `#FF6B6B` | sumy výdavkov |
| Príjmy | Emerald | `#3DDC97` | sumy príjmov |
| Pozadie | `#F9FAFB` | `#07090A` | okno |
| Karta (tmavý) | | `#1C2022` | povrchy |

- Graf používa 8 farieb: Emerald, Gold, petrolejová, šalviová, hnedá, bridlicová, tehlová a slivková. Kategória dostane farbu podľa poradia.
- Typografia: pätkové písmo (Serif) v tučnom reze pre veľké nadpisy a sumy, bezpätkové pre ostatné.
- Tvary: zaoblenie 8 / 14 / 22 / 30 dp, tlačidlá v tvare pilulky. Rozostupy sú 4, 8, 12, 16, 24 a 32 dp.

## „Sklo“ v hlavičke
Android nemá iOS Liquid Glass. Efekt napodobňuje priesvitná karta (biela s 10 % krytím, jemný lesk zhora a 30 % obrys) nad zeleným prechodom. Nepoužívame rozmazanie, takže efekt beží aj na Androide 8 a čitateľnosť nezávisí od obsahu pod kartou. Sklo je iba v hlavičke, nikdy ako karta v karte.

## Pravidlá, ktoré držíme
- Farby a písma idú iba cez tému. Obrazovky nemajú zapísané farby natvrdo.
- Žiadne emoji ako ikony, žiadne štítky veľkými písmenami s rozostupom, žiadna kurzíva v nadpise, žiadne reťazce spojené bodkou.
- Dotykové plochy majú aspoň 48 dp. Ikony majú `contentDescription`, dekorácie (graf, písmenové avatary) sú skryté pred TalkBackom, sumy sú v texte.
- Texty sú v slovenčine v `strings.xml`. Množné čísla idú cez `plurals` a čísla a dátumy sa formátujú podľa lokálu `sk-SK`.

## Obrazovky
1. **Prehľad**: hlavička s mesiacmi a sklom (rozdiel, výdavky, príjmy), kategórie s grafom, plán 10/20/30/40, rezerva, posledné pohyby a konzultácia.
2. **Pohyby**: hlavička so súčtami, záložky Kategórie / Transakcie, filter podľa kategórie a export PDF.
3. **Nový pohyb**: výdavok alebo príjem, suma, vlastný názov, kategórie po sekciách, dátum a opakovanie každý mesiac.
4. **Kalkulačky**: zoznam štyroch kalkulačiek. Každá má výsledok v skle, vstupy, rozpis, upozornenie a konzultáciu.
5. **Nastavenia**: plán domácnosti, pripomienky, opakované platby, export (PDF, CSV, JSON), sprievodca a súkromie.
6. **Sprievodca**: štyri kroky (úvod, spôsob používania, príjem, plán) s ukazovateľom „Krok X z 4“.
