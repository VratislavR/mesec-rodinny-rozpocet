# môj Rozpočet, rodinný rozpočet pre Android

**môj Rozpočet** (pôvodne Mešec; ID v Google Play `sk.vratislavr.rozpocet`, balík kódu `sk.rezo.mesec`) je súkromná offline aplikácia na zapisovanie príjmov a výdavkov domácnosti. Vznikla pre klientov finančnej špecialistky [Anity Klimkovej](https://www.anitaklimkova.sk/). Stavia na jej metóde rodinného rozpočtu (pravidlo 10/20/30/40 a finančná rezerva) a obsahuje jej štyri finančné kalkulačky. Vzhľadom nadväzuje na jej web (tmavozelená, zlatá, pätkové nadpisy) a prehľadom výdavkov na moderné bankové aplikácie.

> Pokoj vo financiách sa dá naplánovať.

[![Android CI](https://github.com/VratislavR/mesec-rodinny-rozpocet/actions/workflows/android.yml/badge.svg)](https://github.com/VratislavR/mesec-rodinny-rozpocet/actions/workflows/android.yml)

| Prehľad | Pohyby | Finančné zdravie | Tmavý režim |
|---|---|---|---|
| ![Prehľad](docs/screenshots/1-prehlad.png) | ![Pohyby](docs/screenshots/2-pohyby.png) | ![Finančné zdravie](docs/screenshots/4-financne-zdravie.png) | ![Tmavý režim](docs/screenshots/1-prehlad-tmavy.png) |

---

## Funkcie

### Rodinný rozpočet
- **Príjmy a výdavky**: suma, vlastný názov (nepovinný, napr. „účtovník“), kategória a dátum. Úprava a mazanie s potvrdením.
- **Výdavky v 6 sekciách** (poradie ako vo formulári), každá sekcia patrí do skupiny pravidla 10/20/30/40:

  | Sekcia | Kategórie | Plán |
  |---|---|---|
  | Sporenie | sporenie | aspoň 10 % |
  | Poistenie, investície a zabezpečenie príjmu | investícia, III. pilier (DDS), životné poistenie, poistenie auta, poistenie nehnuteľnosti, iné poistenie | aspoň 20 % |
  | Bývanie, hypotéka a úvery (skupina Bývanie) | bývanie a energie (aj nájom), hypotéka, spotrebný úver, úver na auto, leasing, kreditná karta / povolené prečerpanie, iný úver | najviac 30 % |
  | Bežné výdavky | potraviny, drogéria, doprava a auto, deti, zdravie a lieky, telefón a internet, oblečenie, domáce zvieratá, iné | najviac 40 % spolu so životným štýlom |
  | Výdavky na životný štýl | reštaurácie a kávičky, predplatné, zábava a voľný čas, darčeky, dovolenky a výlety, starostlivosť o seba, iné | |
  | Výdavky na podnikanie | zdravotné odvody, sociálne odvody, daň / preddavky na daň, iné náklady na podnikanie | mimo plánu |

- **Príjmy**: mzda, príjem z podnikania, prídavky na deti, iné dávky, dôchodok, výnos z investícií, príjem z prenájmu, materská a rodičovská, iný príjem.
- **Príjem domácnosti** jednotlivca alebo celej rodiny: zadáte svoj príjem alebo súčet príjmov všetkých členov, bez ďalších profilov.
- **Plán 10/20/30/40**: pri každej skupine vidíte, koľko ste minuli alebo odložili oproti cieľu a koľko zostáva či chýba. Plán sa počíta zo skutočných príjmov mesiaca alebo z plánovaného príjmu domácnosti.
- **Finančná rezerva**: odporúčaná výška je 6 mesačných výdavkov. Appka ukáže, koľko mesiacov vydrží vaša terajšia rezerva.
- **Mesiace** prepínate pilulkami nad prehľadom, rovnako ako v bankových aplikáciách.

### Opakované platby
Poistku, hypotéku, investíciu, nájom či predplatné zadáte raz s prepínačom **Opakovať každý mesiac**. Appka ich potom sama zapíše každý mesiac v rovnaký deň. Ak mesiac nemá 31. deň, platba sa zapíše posledný deň mesiaca. Ak appku dlho neotvoríte, chýbajúce mesiace doplní naraz. Opakované platby spravujete v Nastaveniach. Zastavenie platby zachová doterajšie pohyby v histórii.

### Prehľad výdavkov
- **Rozdiel** mesiaca veľkým písmom, pod ním výdavky (červené) a príjmy (zelené).
- **Finančné zdravie** priamo na Prehľade: úroveň 1 až 7 z pohybov mesiaca a rezervy z plánu, s odkazom na podrobnú kalkulačku.
- **Koláčový graf** kategórií s percentami, **limity výdavkov**, **vývoj** posledných 6 mesiacov a **ciele sporenia**.
- Záložky **Kategórie / Transakcie**: kategórie zoradené od najväčšej so súčtom a počtom pohybov. Ťuknutím na kategóriu sa zobrazia jej pohyby.
- Transakcie zoskupené po dňoch, opakované platby sú označené.
- **Hľadanie** vo všetkých mesiacoch podľa poznámky, kategórie alebo sumy, bez ohľadu na diakritiku.
- **Odkiaľ boli náklady hradené**: pri pohybe vyberiete bežný účet alebo sporiaci účet.
- Na úvodnej obrazovke je upozornenie, že údaje sú len v telefóne a appka nie je prepojená s bankou ani internetom.

### Sporenie a investície
- Sporiaci účet, investície, **II. pilier** a **III. pilier**: aktuálna hodnota z výpisu a aktuálne ročné zhodnotenie v %.
- Pri II. pilieri mesačný príspevok zo mzdy, pri III. pilieri **príspevok zamestnávateľa**.
- **Prepojenie s opakovanými platbami**, ktoré do účtu posielate (napr. mesačná investícia do ETF). Appka ukáže, koľko mesačne do účtu ide, a odhadne hodnotu o rok.
- Investičné účty a piliere sa započítajú do finančného zdravia.

### Limity, ciele a vývoj
- **Limity výdavkov** pre kategórie (Nastavenia). Pri 80 percentách a po prekročení príde notifikácia.
- **Ciele sporenia**: názov, cieľová suma, voliteľný termín a mesačná suma, ktorú treba odkladať. Vklad sa zapíše aj ako výdavok Sporenie.
- **Vývoj v čase**: graf príjmov a výdavkov za 12 mesiacov a súčty po rokoch.

### Widget a zámok
- **Widget na ploche**: rozdiel a výdavky tohto mesiaca a tlačidlo Pridať pohyb.
- **Zámok appky** odtlačkom prsta, tvárou alebo PIN kódom telefónu (androidx.biometric). Po 30 sekundách v pozadí sa appka znovu zamkne.

### Kalkulačky
Vzorce zodpovedajú kalkulačkám na webe anitaklimkova.sk (stav 12/2026):

| Kalkulačka | Čo počíta |
|---|---|
| **Náklady na bývanie** | byt alebo dom, vlastník alebo nájomník, s úverom alebo bez neho. Mesačný súčet splátok, energií, poistenia, internetu, odpadu a údržby (ročné položky / 12). |
| **Náklady na auto** | poistenie, pneumatiky, palivo, servis, poplatky (STK / 24) a strata hodnoty `(cena − zostatková hodnota) / roky / 12` alebo splátka úveru. Výsledkom je cena za mesiac, za rok aj za kilometer. |
| **Finančné zdravie** | 7 úrovní, od finančnej krízy po finančnú slobodu, podľa cash flow, rezervy, investícií a podielu pasívneho príjmu. K tomu odporúčané kroky a 6 ukazovateľov s hodnotením (rezerva, úvery k príjmu, bývanie k príjmu, miera sporenia, pasívny príjem, majetok). |
| **FIRE a dôchodková renta** | potrebná suma `renta × 12 × roky poberania` a mesačný vklad `cieľ × r / ((1 + r)^n − 1)` pri mesačnom úročení. Navyše pravidlo 4 %: majetok, z ktorého by renta plynula natrvalo. |
| **Hrubá mzda na čistú** | pravidlá 2026: odvody 9,4 % (strop 16 764 €) a 5 %, nezdaniteľná časť 497,23 € (krátená nad 2 173,59 €), pásma dane 19/25/30/35 %, daňový bonus 100 € / 50 € na dieťa s krátením nad 2 286 € a limitom 29 až 64 % základu. |
| **Latte faktor** | `cena × koľkokrát × obdobie` (deň 30,416, týždeň 4, mesiac 1), za rok, za 5 rokov a hodnota pri investovaní na 10 rokov. |
| **Inflačná kalkulačka** | `suma / (1 + i)^n`, potrebná suma `suma × (1 + i)^n` a porovnanie šiestich typov investícií ako na webe. |
| **Refinancovanie hypotéky** | anuitná splátka pri starej a novej sadzbe, úspora `(rozdiel × 12 × roky)` ako na webe a navyše úspora po odpočítaní nákladov. |
| **Test typu investora, kvíz finančnej gramotnosti** | odkaz na web anitaklimkova.sk. |

Predvolené hodnoty sú bežné sumy slovenskej domácnosti v roku 2026 (napr. bývanie bez hypotéky okolo 330 €/mes. podľa TASR, teplo okolo 1 000 €/rok podľa ÚRSO, ročná diaľničná známka 90 €, priemerná čistá mzda okolo 1 280 €). Kalkulačky si zadané hodnoty pamätajú. Tlačidlo **Pridať do rozpočtu** zapíše vybrané mesačné sumy ako opakované platby od budúceho mesiaca a Finančné zdravie si vie hodnoty **načítať z rozpočtu**.

Pri každej kalkulačke je odkaz na bezplatnú konzultáciu s Anitou.

### Export a zálohy
Súbor uložíte, kam chcete: do telefónu, na Disk Google alebo ho pošlete e-mailom (systémový výber súboru, appka nepotrebuje oprávnenia).
- **PDF report mesiaca** (A4): súhrn, plnenie plánu 10/20/30/40, kategórie a zoznam pohybov.
- **CSV pre Excel**: bodkočiarka, desatinná čiarka a UTF-8 s BOM, takže sa slovenský Excel otvorí správne. Výdavky sú záporné, stĺpce sú dátum, typ, skupina, kategória, suma a poznámka. Súbor sa hodí aj pre Power Query.
- **JSON záloha** všetkých údajov: plán s limitmi, ciele, sporiace a investičné účty, opakované platby a pohyby (`format: "mesec-export"`, `version: 3`, sumy v centoch).
- **Napíšte nám**: v Nastaveniach a na konci Prehľadu otvorí e-mail na info@anitaklimkova.sk s verziou appky v predmete.
- **Obnova zo zálohy** (napr. po výmene telefónu): appka súbor najprv celý overí, ukáže, čo obsahuje, a až po potvrdení nahradí údaje. Prečíta aj zálohy verzie 1.

### Sprievodca a pripomienky
Pri prvom spustení vás štyri kroky prevedú metódou: čo appka robí, ako chcete appku používať, príjem domácnosti a náhľad plánu s rezervou. Sprievodcu sa dá kedykoľvek spustiť znova.

Spôsob používania mení len pripomienky, appka vyzerá vždy rovnako. Zmeníte ho v Nastaveniach:
- **Pravidelne sledovať financie**: každý večer o 20:00 pripomienka zapísať výdavky.
- **Raz za čas skontrolovať**: pripomienka prehľadu raz za pol roka.
- **Len príležitostne**: pripomienka raz ročne.

## Súkromie
- Údaje zostávajú **len v telefóne** (Room databáza). Appka nemá povolenie INTERNET, nepotrebuje účet a nepripája sa k banke.
- Záloha do cloudu (Android Auto Backup) je vypnutá. Údaje opustia telefón len exportom, ktorý spustíte vy.
- Pripomienky plánuje telefón sám (AlarmManager), bez servera. Povolenie notifikácií appka pýta až pri výbere spôsobu používania.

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
├── ui/          BudgetScreens.kt (prehľad, pohyby, hľadanie, úprava), CalculatorScreens.kt, SettingsScreens.kt
│                (nastavenia, sprievodca), MoreScreens.kt (ciele, vývoj, zámok), Components.kt, ViewModels.kt, theme/
├── MainActivity.kt  navigácia, zámok a zápis opakovaných platieb pri otvorení appky
├── BudgetWidget.kt  widget na ploche
└── MesecApp.kt      databáza a repozitár
```

## Zostavenie
Projekt zostavuje GitHub Actions (Gradle 9.9.3, Java 21): unit testy, lint, debug APK a kontrolné release zostavenie (R8). Hotové APK a náhľady obrazoviek si stiahnete z artefaktov behu.

### Vydanie pre Google Play
Texty obchodu sú v [docs/store/listing-sk.md](docs/store/listing-sk.md), zásady ochrany súkromia na [GitHub Pages](https://vratislavr.github.io/mesec-rodinny-rozpocet/privacy/). Ikonu 512 × 512, hlavný obrázok 1024 × 500 a snímky v pomere 9:16 vytvorí `StoreAssetsTest` v artefakte `mesec-screenshots` (priečinok `store`).

Po pridaní značky `v*` (napr. `v1.2.0`) CI zostaví **podpísaný AAB** pre Google Play, podpísané APK a `mapping.txt` (na čitateľné chyby v Play Console) a priloží ich k vydaniu na GitHube. Podpisuje upload kľúčom z tajomstiev repozitára, kľúč v repozitári nie je:

| Tajomstvo | Obsah |
|---|---|
| `MESEC_KEYSTORE_BASE64` | súbor kľúča `.jks` v base64 |
| `MESEC_KEYSTORE_PASSWORD` | heslo súboru kľúča |
| `MESEC_KEY_ALIAS` | alias kľúča |
| `MESEC_KEY_PASSWORD` | heslo kľúča (pri PKCS12 rovnaké ako heslo súboru) |

V Play Console zapnite Podpisovanie aplikácií Google Play. Google potom aplikáciu podpisuje vlastným kľúčom a stratený upload kľúč sa dá vymeniť.

Lokálne (Android Studio alebo Gradle 9.9.3 a Android SDK):

```bash
gradle testDebugUnitTest lintDebug assembleDebug
```

Testy:
- `LogicTest`: vzorce kalkulačiek (overené na predvolených hodnotách webu), úrovne a ukazovatele finančného zdravia, načítanie súm, súčty, CSV a opakované platby (31. deň vo februári, doplnenie viacerých mesiacov), odvody mimo plánu a termíny pripomienok.
- `ExportTest`: štruktúra JSON zálohy.
- `FeatureTest`: obnova zálohy (tam a späť, odmietnutie cudzieho súboru), limity, vývoj po mesiacoch a rokoch, mesačný vklad na cieľ, hľadanie bez diakritiky.
- `MigrationTest`: databáza z verzie 1.1.0 sa otvorí vo verzii 1.2.0 bez straty údajov.
- `ScreenshotTest`: náhľady obrazoviek cez Robolectric, ukladajú sa do `app/build/screenshots/`.

## Upozornenie
Výpočty sú orientačné a nenahrádzajú individuálne finančné poradenstvo. Meno, metóda a kalkulačky patria Anite Klimkovej. Appka je určená pre jej klientov.

## Licencia
Kód je pod licenciou [MIT](LICENSE).
