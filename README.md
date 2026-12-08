# Mešec, rodinný rozpočet pre Android

**Mešec** je súkromná offline aplikácia na zapisovanie príjmov a výdavkov domácnosti. Vznikla pre klientov finančnej špecialistky [Anity Klimkovej](https://www.anitaklimkova.sk/). Stavia na jej metóde rodinného rozpočtu (pravidlo 10/20/30/40 a finančná rezerva) a obsahuje jej štyri finančné kalkulačky. Vzhľadom nadväzuje na jej web (tmavozelená, zlatá, pätkové nadpisy) a prehľadom výdavkov na moderné bankové aplikácie.

> Pokoj vo financiách sa dá naplánovať.

[![Android CI](https://github.com/VratislavR/mesec-rodinny-rozpocet/actions/workflows/android.yml/badge.svg)](https://github.com/VratislavR/mesec-rodinny-rozpocet/actions/workflows/android.yml)

| Prehľad | Pohyby | Finančné zdravie | Tmavý režim |
|---|---|---|---|
| ![Prehľad](docs/screenshots/1-prehlad.png) | ![Pohyby](docs/screenshots/2-pohyby.png) | ![Finančné zdravie](docs/screenshots/4-financne-zdravie.png) | ![Tmavý režim](docs/screenshots/1-prehlad-tmavy.png) |

---

## Funkcie

### Rodinný rozpočet
- **Príjmy a výdavky** so sumou, kategóriou, dátumom a poznámkou. Úprava a mazanie s potvrdením.
- **34 kategórií** podľa šablóny rodinného rozpočtu, rozdelených do štyroch skupín:

  | Skupina | Podiel z príjmu | Príklady |
  |---|---|---|
  | Investície a dlhodobé úspory | aspoň 10 % | investovanie, sporenie na ciele |
  | Rezerva a zabezpečenie príjmu | aspoň 20 % | finančná rezerva, životné poistenie, dane |
  | Úvery a hypotéky | najviac 30 % | hypotéka, spotrebný úver, lízing, kreditka |
  | Bežné výdavky | najviac 40 % | bývanie, potraviny, deti, doprava, záľuby |

- **Plán 10/20/30/40**: pri každej skupine vidíte, koľko ste minuli alebo odložili oproti cieľu a koľko zostáva či chýba. Plán sa počíta zo skutočných príjmov mesiaca alebo z plánovaného príjmu domácnosti.
- **Finančná rezerva**: odporúčaná výška je 6 mesačných výdavkov. Appka ukáže, koľko mesiacov vydrží vaša terajšia rezerva.
- **Mesiace** prepínate pilulkami nad prehľadom, rovnako ako v bankových aplikáciách.

### Opakované platby
Poistku, hypotéku, investíciu, nájom či predplatné zadáte raz s prepínačom **Opakovať každý mesiac**. Appka ich potom sama zapíše každý mesiac v rovnaký deň. Ak mesiac nemá 31. deň, platba sa zapíše posledný deň mesiaca. Ak appku dlho neotvoríte, chýbajúce mesiace doplní naraz. Opakované platby spravujete v Nastaveniach. Zastavenie platby zachová doterajšie pohyby v histórii.

### Prehľad výdavkov
- **Rozdiel** mesiaca veľkým písmom, pod ním výdavky (červené) a príjmy (zelené).
- **Koláčový graf** kategórií s percentami.
- Záložky **Kategórie / Transakcie**: kategórie zoradené od najväčšej so súčtom a počtom pohybov. Ťuknutím na kategóriu sa zobrazia jej pohyby.
- Transakcie zoskupené po dňoch, opakované platby sú označené.

### Kalkulačky
Vzorce zodpovedajú kalkulačkám na webe anitaklimkova.sk (stav 12/2026):

| Kalkulačka | Čo počíta |
|---|---|
| **Náklady na bývanie** | byt alebo dom, vlastník alebo nájomník, s úverom alebo bez neho. Mesačný súčet splátok, energií, poistenia, internetu, odpadu a údržby (ročné položky / 12). |
| **Náklady na auto** | poistenie, pneumatiky, palivo, servis, poplatky (STK / 24) a strata hodnoty `(cena − zostatková hodnota) / roky / 12` alebo splátka úveru. Výsledkom je cena za mesiac, za rok aj za kilometer. |
| **Finančné zdravie** | 7 úrovní, od finančnej krízy po finančnú slobodu, podľa cash flow, rezervy, investícií a podielu pasívneho príjmu. K tomu odporúčané kroky a 6 ukazovateľov s hodnotením (rezerva, úvery k príjmu, bývanie k príjmu, miera sporenia, pasívny príjem, majetok). |
| **FIRE a dôchodková renta** | potrebná suma `renta × 12 × roky poberania` a mesačný vklad `cieľ × r / ((1 + r)^n − 1)` pri mesačnom úročení. Navyše pravidlo 4 %: majetok, z ktorého by renta plynula natrvalo. |

Pri každej kalkulačke je odkaz na bezplatnú konzultáciu s Anitou.

### Export a zálohy
Súbor uložíte, kam chcete: do telefónu, na Disk Google alebo ho pošlete e-mailom (systémový výber súboru, appka nepotrebuje oprávnenia).
- **PDF report mesiaca** (A4): súhrn, plnenie plánu 10/20/30/40, kategórie a zoznam pohybov.
- **CSV pre Excel**: bodkočiarka, desatinná čiarka a UTF-8 s BOM, takže sa slovenský Excel otvorí správne. Výdavky sú záporné, stĺpce sú dátum, typ, skupina, kategória, suma a poznámka. Súbor sa hodí aj pre Power Query.
- **JSON záloha** všetkých údajov: plán, opakované platby a pohyby (`format: "mesec-export"`, `version: 1`, sumy v centoch).

### Sprievodca
Pri prvom spustení vás tri kroky prevedú metódou: čo appka robí, čistý mesačný príjem domácnosti a náhľad plánu s rezervou. Sprievodcu sa dá kedykoľvek spustiť znova.

## Súkromie
- Údaje zostávajú **len v telefóne** (Room databáza). Appka nemá povolenie INTERNET, nepotrebuje účet a nepripája sa k banke.
- Záloha do cloudu (Android Auto Backup) je vypnutá. Údaje opustia telefón len exportom, ktorý spustíte vy.

## Dizajn
- Farby Anity Klimkovej: tmavozelená `#013220`, smaragdová `#026440` a zlatá `#C99D49`. Nadpisy sú pätkové, tlačidlá zaoblené do tvaru pilulky.
- Zelená hlavička s prechodom a priesvitnou „sklenenou“ kartou so súhrnom.
- Prehľad výdavkov podľa vzoru bankových aplikácií: rozdiel v strede, výdavky a príjmy vedľa seba, koláčový graf, kategórie s farebným písmenom.
- Svetlý aj tmavý režim, Material 3, celá obrazovka (edge-to-edge), podpora veľkého písma a TalkBacku.

Podrobnosti sú v [docs/DESIGN.md](docs/DESIGN.md).

## Technológie
- Kotlin 2.5, Jetpack Compose (BOM 2026.12), Material 3, adaptívna navigácia (lišta, rail alebo panel podľa veľkosti displeja)
- Room (KSP), Navigation Compose, ViewModel + StateFlow, SharedPreferences pre plán
- `android.graphics.pdf.PdfDocument` pre PDF, `org.json` pre JSON, bez ďalších knižníc
- minSdk 26 (Android 8.0), targetSdk 36, compileSdk 37.1

```
app/src/main/java/sk/rezo/mesec/
├── data/        Model.kt (entity, DAO, opakované platby), Repository.kt, Budget.kt (súčty, formáty, CSV),
│                Calculators.kt (vzorce kalkulačiek), Export.kt (JSON, PDF)
├── ui/          BudgetScreens.kt (prehľad, pohyby, úprava), CalculatorScreens.kt, SettingsScreens.kt
│                (nastavenia, sprievodca), Components.kt, ViewModels.kt, theme/
├── MainActivity.kt  navigácia a zápis opakovaných platieb pri otvorení appky
└── MesecApp.kt      databáza a repozitár
```

## Zostavenie
Projekt zostavuje GitHub Actions (Gradle 9.9.3, Java 21): unit testy, lint a debug APK. Hotové APK a náhľady obrazoviek si stiahnete z artefaktov behu. Po pridaní značky `v*` (napr. `v1.0.0`) sa APK priloží k vydaniu.

Lokálne (Android Studio alebo Gradle 9.9.3 a Android SDK):

```bash
gradle testDebugUnitTest lintDebug assembleDebug
```

Testy:
- `LogicTest`: vzorce kalkulačiek (overené na predvolených hodnotách webu), úrovne a ukazovatele finančného zdravia, načítanie súm, súčty, CSV a opakované platby (31. deň vo februári, doplnenie viacerých mesiacov).
- `ExportTest`: štruktúra JSON zálohy.
- `ScreenshotTest`: náhľady obrazoviek cez Robolectric, ukladajú sa do `app/build/screenshots/`.

## Upozornenie
Výpočty sú orientačné a nenahrádzajú individuálne finančné poradenstvo. Meno, metóda a kalkulačky patria Anite Klimkovej. Appka je určená pre jej klientov.

## Licencia
Kód je pod licenciou [MIT](LICENSE).
