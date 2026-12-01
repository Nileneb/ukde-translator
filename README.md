# Offline-Übersetzer Ukrainisch ↔ Deutsch für die Pflege (Android)

**DE:** Eine kostenlose App für ukrainische Pflegekräfte in Deutschland. Sie übersetzt Text, Sprache und Fotos (z. B. Briefe, Schilder, Formulare) zwischen Ukrainisch und Deutsch und liest die Übersetzung vor. Alles läuft **auf dem Handy, ohne Internet**: Gespräche mit Patient:innen und Kolleg:innen verlassen das Gerät nie.

**UK:** Безкоштовний застосунок для українських медсестер і доглядальниць у Німеччині. Перекладає текст, мовлення та фото (листи, вивіски, бланки) між українською та німецькою і озвучує переклад. Усе працює **на телефоні без інтернету**: розмови з пацієнтами та колегами ніколи не залишають пристрій.

- [App installieren / Як встановити](#app-installieren--як-встановити)
- [Wegweiser: Als Pflegekraft in Deutschland arbeiten](#wegweiser-als-pflegekraft-in-deutschland-arbeiten)
- [Довідник: робота медсестрою в Німеччині](#довідник-робота-медсестрою-в-німеччині)
- [Mitmachen: Übersetzungen prüfen / Допоможіть перевірити переклад](#mitmachen-übersetzungen-prüfen--допоможіть-перевірити-переклад)
- [Technik](#technik) · [Lizenzen](#lizenzen)

---

## App installieren / Як встановити

**Voraussetzungen:** Android 8 oder neuer, ca. 2 GB freier Speicher. Beim ersten Start lädt die App einmalig die Sprachmodelle (ca. 1,3 GB, am besten im WLAN), danach läuft alles offline.

### Weg 1, empfohlen: Google Play (Beta-Test)

Die App kommt in den Google Play Store, damit du sie aus einer vertrauenswürdigen Quelle bekommst und Updates automatisch erhältst. Dafür suchen wir gerade Tester:innen ([siehe unten](#mitmachen-übersetzungen-prüfen--допоможіть-перевірити-переклад)). Schreib eine E-Mail mit der Adresse deines Google-Kontos an **bene@linn.games**, dann bekommst du einen Einladungslink und installierst die App ganz normal über Google Play.

### Weg 2: APK direkt von GitHub, nur wenn du weißt, was du tust

> [!CAUTION]
> Android blockiert Apps außerhalb des Play Stores **aus gutem Grund**. Die Erlaubnis **„Unbekannte Apps installieren“** schaltet einen wichtigen Schutz ab. Betrüger:innen verschicken gezielt APK-Dateien über WhatsApp, Telegram oder SMS, die dann Bankdaten oder Chats stehlen.
>
> - Lade die APK **nur** von der offiziellen Seite [github.com/Nileneb/ukde-translator/releases](https://github.com/Nileneb/ukde-translator/releases), **nie** aus einem Messenger und nie, wenn dir jemand eine Datei schickt, auch nicht „von uns“.
> - Erlaube die Installation **nur für die eine App**, mit der du die Datei öffnest (z. B. Chrome), und **schalte die Erlaubnis danach wieder aus**.
> - Wenn du unsicher bist: Nimm Weg 1.

1. Öffne auf dem Handy [die neueste Version](https://github.com/Nileneb/ukde-translator/releases/latest) und tippe unter **Assets** auf die Datei mit der Endung **`.apk`**.
2. Öffne die heruntergeladene Datei. Android meldet, dass die Installation aus dieser Quelle nicht erlaubt ist. Tippe auf **Einstellungen** und aktiviere **„Dieser Quelle vertrauen“** bzw. **„Aus dieser Quelle zulassen“**.
3. Tippe auf **Installieren**. Google Play Protect warnt eventuell vor einer „unbekannten App“. Das ist bei Apps außerhalb des Play Stores normal. Fahre nur fort, wenn du die Datei selbst von der offiziellen GitHub-Seite geladen hast.
4. **Erlaubnis wieder ausschalten:** Einstellungen → Apps → Spezieller Zugriff (Samsung: Einstellungen → Apps → ⋮ → Spezieller Zugriff) → **Unbekannte Apps installieren** → Chrome (bzw. die App aus Schritt 2) → **aus**.
5. App öffnen und die Sprachmodelle laden.

**Echtheit prüfen (für Fortgeschrittene):** Jede offizielle Version ist mit demselben Schlüssel signiert. SHA-256 des Zertifikats:
`49:A2:BC:C4:0C:5C:88:BA:EB:C4:6C:16:B7:62:A9:CA:34:69:5B:18:26:F8:B4:2A:1B:B4:2A:D0:81:71:2E:0D`
Prüfen z. B. mit `apksigner verify --print-certs app.apk`. Updates lassen sich nur über eine Version mit genau dieser Signatur installieren. Meldet Android beim Update einen Signaturkonflikt, stammt die Datei **nicht** von uns: nicht installieren!

**UK:** **Вимоги:** Android 8 або новіший, близько 2 ГБ вільної пам'яті. Під час першого запуску застосунок один раз завантажує мовні моделі (≈1,3 ГБ, краще через Wi-Fi), далі все працює без інтернету.

**Спосіб 1, рекомендований: Google Play (бета-тест).** Напиши на **bene@linn.games** адресу свого Google-акаунта. Ти отримаєш посилання-запрошення і встановиш застосунок звичайним способом через Google Play, з автоматичними оновленнями.

**Спосіб 2: APK з GitHub, лише якщо ти знаєш, що робиш.**

> [!CAUTION]
> Android блокує застосунки поза Play Store **недарма**. Дозвіл **«Встановлення невідомих застосунків»** вимикає важливий захист. Шахраї навмисно надсилають APK-файли через WhatsApp, Telegram чи SMS, щоб красти банківські дані або переписки.
>
> - Завантажуй APK **лише** з офіційної сторінки [github.com/Nileneb/ukde-translator/releases](https://github.com/Nileneb/ukde-translator/releases), **ніколи** з месенджера і ніколи, якщо хтось надіслав тобі файл, навіть «від нас».
> - Дозволяй встановлення **лише для одного застосунку**, яким відкриваєш файл (напр. Chrome), і **потім вимкни дозвіл**.
> - Якщо сумніваєшся, обери спосіб 1.

1. Відкрий на телефоні [найновішу версію](https://github.com/Nileneb/ukde-translator/releases/latest) і в розділі **Assets** торкнися файлу із закінченням **`.apk`**.
2. Відкрий завантажений файл. Android повідомить, що встановлення з цього джерела заборонене. Торкнися **Налаштування** й увімкни **«Дозволити з цього джерела»**.
3. Торкнися **Встановити**. Google Play Protect може попередити про «невідомий застосунок». Для застосунків поза Play Store це нормально. Продовжуй лише тоді, коли сама завантажила файл з офіційної сторінки GitHub.
4. **Вимкни дозвіл знову:** Налаштування → Застосунки → Спеціальний доступ (Samsung: Налаштування → Програми → ⋮ → Спеціальний доступ) → **Встановлення невідомих застосунків** → Chrome → **вимкнути**.
5. Відкрий застосунок і завантаж мовні моделі.

**Перевірка справжності:** SHA-256 сертифіката наведено вище. Якщо під час оновлення Android повідомляє про конфлікт підписів, файл **не від нас**: не встановлюй його!

---

## Wegweiser: Als Pflegekraft in Deutschland arbeiten

> Stand: Dezember 2026. Allgemeine Orientierung, keine Rechtsberatung. Verbindlich entscheiden die zuständigen Behörden.
> Die ukrainische Fassung ist noch **nicht von Muttersprachler:innen geprüft**. [Hilf mit!](#mitmachen-übersetzungen-prüfen--допоможіть-перевірити-переклад)

### 1. Aufenthalt und Arbeitserlaubnis
- Wer aus der Ukraine geflüchtet ist, bekommt **vorübergehenden Schutz nach § 24 AufenthG**. Die EU hat ihn bis **4. März 2028** verlängert.
- Mit diesem Titel darfst du **sofort jede Arbeit annehmen**. Eine Zustimmung der Arbeitsagentur ist nicht nötig.
- Für die Zeit danach gibt es eigene Aufenthaltstitel für Fachkräfte:
  - **§ 16d**: Arbeiten, während die Anerkennung läuft (Anerkennungspartnerschaft).
  - **§ 18a**: anerkannte Pflegefachkraft.

### 2. Anerkennung als Pflegefachkraft
1. **Antrag beim Landesamt des Bundeslands**, in dem du arbeiten willst. Welche Stelle zuständig ist, zeigt der [Anerkennungs-Finder](https://www.anerkennung-in-deutschland.de).
2. **Unterlagen:** Diplom, Fächer- und Stundenübersicht, Nachweise über Berufserfahrung, Lebenslauf, Pass, Führungszeugnis und ärztliches Attest. Dazu beglaubigte Übersetzungen, meist mit **Apostille**.
3. **Ergebnis:** Ukrainische Abschlüsse werden fast immer **mit Auflagen** anerkannt. Du kannst auf die lange Gleichwertigkeitsprüfung **verzichten** (§ 40 Abs. 3a PflBG) und direkt eine Ausgleichsmaßnahme wählen:
   - **Kenntnisprüfung**: mündlicher und praktischer Teil des deutschen Examens, meist mit Vorbereitungskurs, **oder**
   - **Anpassungslehrgang**: meist 6–12 Monate im Betrieb.
   
   Achtung: Der Verzicht ist **unwiderruflich**, und deine Berufserfahrung zählt dann nicht mehr. Lass dich vorher beraten.
4. **Deutsch B2** (in manchen Ländern B2 Pflege) ist fast immer Pflicht und dauert von null etwa 9–12 Monate.
5. **Bis zur Anerkennung** darfst du als **Pflegehelfer:in** arbeiten und verdienst ab dem ersten Monat.
6. **Kosten:** Verfahren ca. 100–600 €, dazu Übersetzungen. Sprachkurs, Vorbereitungskurs und Anpassungslehrgang zahlt oft der Arbeitgeber, also danach fragen.

Kostenlose Beratung: [Anerkennung in Deutschland](https://www.anerkennung-in-deutschland.de), [ZSBA – Zentrale Servicestelle Berufsanerkennung](https://www.anerkennung-in-deutschland.de/html/de/pro/zsba.php), [IQ Netzwerk](https://www.netzwerk-iq.de), [Make it in Germany](https://www.make-it-in-germany.com).

### 3. Deine Rechte
- **Pflegemindestlohn** in Altenpflege und Krankenpflege (seit 1. Juli 2026, brutto pro Stunde):
  - Pflegehilfskräfte: **16,52 €**
  - qualifizierte Pflegehilfskräfte: **17,80 €**
  - Pflegefachkräfte: **21,03 €**
  - Ab 1. Juli 2027: 16,95 € / 18,26 € / 21,58 €
- **Schriftlicher Arbeitsvertrag**, den du **verstehst**. Lass ihn dir übersetzen, z. B. mit dieser App, und unterschreib nichts, was du nicht verstehst.
- **Mindestens 20 Urlaubstage** bei einer 5-Tage-Woche. **Lohn bei Krankheit** für 6 Wochen. Gesetzliche Kranken-, Renten- und Arbeitslosenversicherung.
- **Dein Pass gehört dir.** Kein Arbeitgeber, Vermittler oder Vermieter darf ihn behalten.
- **Vermittler dürfen von dir höchstens 2.000 € verlangen**, und zwar **erst nach** einem zustande gekommenen Arbeitsvertrag (§ 296 SGB III). **Vorschüsse sind verboten.** Seriöse Vermittler nehmen von Pflegekräften **gar nichts**, sie werden vom Arbeitgeber bezahlt.
- **Wohnung und Job sind zwei getrennte Verträge.** Kündigst du den Job, darfst du deshalb nicht die Wohnung verlieren, und umgekehrt.
- **Rückzahlungsklauseln** (z. B. für Sprachkurse) sind nur in engen Grenzen erlaubt und oft unwirksam. Lass sie prüfen.

### 4. ⚠️ Warnzeichen: Hier stimmt etwas nicht!

> [!CAUTION]
> **Das ist nicht normal, vieles davon ist in Deutschland verboten.** Wenn dir auch nur **eines** davon passiert:
>
> - Geld **vorab**: Gebühren, „Bearbeitung“, „Visum“, „Garantie“. Eine Vermittlung darf von dir **kein Geld im Voraus** verlangen (§ 296 SGB III).
> - Pass, Diplom oder Bankkarte sollen bei ihnen „sicher verwahrt“ werden.
> - Wohnung nur zusammen mit dem Job, Miete wird direkt vom Lohn abgezogen, Schulden beim Vermittler.
> - Kein schriftlicher Vertrag, kein Vertrag auf Ukrainisch, Druck nach dem Motto „heute unterschreiben oder der Platz ist weg“.
> - Versprechen wie „**sofort Fachkraft**, 4.000 € netto“ ohne Anerkennung.
> - Kontakt nur über Messenger oder Dating-Apps, kein Impressum, keine Firmenadresse.
> - **Heirat** als „schnelle Lösung“ für Aufenthalt oder Job. Für Ukrainer:innen ist das **nicht nötig**, du hast mit § 24 schon ein Aufenthaltsrecht.
> - Du darfst nicht allein telefonieren, dein Handy wird kontrolliert, du wirst isoliert.
>
> **Dann sofort:**
> 1. **Nichts unterschreiben, nichts bezahlen, keine Dokumente abgeben.**
> 2. **Anrufen**, kostenlos, anonym, rund um die Uhr, auch auf Ukrainisch: **Hilfetelefon 08000 116 016**.
> 3. Bei Gefahr, Drohung oder Gewalt: **Polizei 110**.
> 4. Bei Fragen zu Vertrag oder Lohn: [Faire Integration](https://www.faire-integration.de) (kostenlose Beratung, mehrsprachig).
>
> Die Beratung ist **anonym**. Dein Aufenthaltsrecht nach § 24 hängt **nicht** an diesem Job oder dieser Agentur.

Positiv erkennbar: das staatliche Gütesiegel [**„Faire Anwerbung Pflege Deutschland“**](https://www.faire-anwerbung-pflege-deutschland.de) (Arbeitgeber zahlt, Pflegekraft zahlt nichts).

### 5. Hilfe, kostenlos und vertraulich
| Was | Wer | Kontakt |
|---|---|---|
| Notfall | Polizei / Rettung | **110** / **112** |
| Gewalt, Ausbeutung, Frauenhandel, 24 h, **auch auf Ukrainisch** | Hilfetelefon „Gewalt gegen Frauen“ | **08000 116 016** |
| Arbeitsrecht, Lohn, Vertrag, mehrsprachig | Faire Integration | [faire-integration.de](https://www.faire-integration.de) |
| Verdacht auf Menschenhandel oder Ausbeutung | KOK e.V. (Fachberatungsstellen bundesweit) | [kok-gegen-menschenhandel.de](https://www.kok-gegen-menschenhandel.de) |
| Anerkennung des Berufs | Anerkennung in Deutschland / ZSBA | [anerkennung-in-deutschland.de](https://www.anerkennung-in-deutschland.de) |
| Allgemeine Infos für Ukrainer:innen | Bundesregierung | [germany4ukraine.de](https://www.germany4ukraine.de) |

---

## Довідник: робота медсестрою в Німеччині

> Станом на грудень 2026 року. Загальна орієнтація, не юридична консультація. Остаточні рішення ухвалюють відповідні органи.
> Український текст ще **не перевірили носії мови**. Якщо бачиш помилку, [допоможи нам](#mitmachen-übersetzungen-prüfen--допоможіть-перевірити-переклад)!

### 1. Перебування та дозвіл на роботу
- Особи, які втекли з України, отримують **тимчасовий захист за § 24 AufenthG**. ЄС продовжив його до **4 березня 2028 року**.
- З цим статусом ти **можеш одразу працювати на будь-якій роботі**. Згода служби зайнятості не потрібна.
- На подальший час є окремі дозволи для фахівців:
  - **§ 16d**: робота під час процедури визнання.
  - **§ 18a**: визнана медсестра.

### 2. Визнання диплома медсестри
1. **Заява до земельного відомства** тієї федеральної землі, де ти хочеш працювати. Яке відомство відповідає за твій випадок, показує [Anerkennungs-Finder](https://www.anerkennung-in-deutschland.de).
2. **Документи:** диплом, додаток із предметами та годинами, підтвердження досвіду роботи, резюме, паспорт, довідка про несудимість і медична довідка. До них потрібні засвідчені переклади, зазвичай з **апостилем**.
3. **Результат:** українські дипломи майже завжди визнають **з умовами**. Можна **відмовитися** від тривалої перевірки рівноцінності (§ 40 Abs. 3a PflBG) і одразу обрати компенсаційний захід:
   - **Kenntnisprüfung**: усна та практична частина німецького іспиту, зазвичай після підготовчого курсу, **або**
   - **Anpassungslehrgang**: адаптаційне навчання на роботі, зазвичай 6–12 місяців.
   
   Увага: відмова **остаточна**, і твій досвід роботи тоді вже не враховується. Перед рішенням проконсультуйся.
4. **Німецька мова рівня B2** (у деяких землях B2 для медицини) потрібна майже завжди. З нуля це приблизно 9–12 місяців навчання.
5. **До визнання** ти можеш працювати **помічницею з догляду (Pflegehelferin)** і отримувати зарплату з першого місяця.
6. **Витрати:** процедура ≈ 100–600 € плюс переклади. Мовний курс, підготовку та адаптаційне навчання часто оплачує роботодавець, тож обов'язково запитай.

Безкоштовні консультації: [Anerkennung in Deutschland](https://www.anerkennung-in-deutschland.de) (є українською), [ZSBA](https://www.anerkennung-in-deutschland.de/html/de/pro/zsba.php), [IQ Netzwerk](https://www.netzwerk-iq.de), [Make it in Germany](https://www.make-it-in-germany.com/uk/).

### 3. Твої права
- **Мінімальна зарплата в догляді** (з 1 липня 2026 року, брутто за годину):
  - помічниці з догляду: **16,52 €**
  - кваліфіковані помічниці: **17,80 €**
  - медсестри (Pflegefachkraft): **21,03 €**
  - З 1 липня 2027 року: 16,95 € / 18,26 € / 21,58 €
- **Письмовий трудовий договір**, який ти **розумієш**. Перекладай його, наприклад цим застосунком, і не підписуй нічого незрозумілого.
- **Щонайменше 20 днів відпустки** при п'ятиденному робочому тижні. **Оплата лікарняних** протягом 6 тижнів. Державне медичне, пенсійне страхування та страхування на випадок безробіття.
- **Твій паспорт належить тобі.** Жоден роботодавець, посередник чи орендодавець не має права його забирати.
- **Посередник може вимагати від тебе щонайбільше 2 000 €**, і **лише після** укладення трудового договору (§ 296 SGB III). **Передоплати заборонені.** Сумлінні посередники **взагалі нічого не беруть** від медсестер, їм платить роботодавець.
- **Житло і робота — це два окремі договори.** Якщо ти звільняєшся з роботи, ти не повинна через це втратити житло, і навпаки.
- **Умови про повернення витрат** (наприклад, за мовні курси) дозволені лише в чітких межах і часто недійсні. Покажи їх фахівцеві.

### 4. ⚠️ Тривожні ознаки: тут щось не так!

> [!CAUTION]
> **Це не норма, багато з цього в Німеччині заборонено.** Якщо з тобою трапилося хоча б **одне** з цього:
>
> - Гроші **наперед**: «збір», «оформлення», «віза», «гарантія». Посередник **не має права брати з тебе гроші наперед** (§ 296 SGB III).
> - Паспорт, диплом або банківську картку пропонують «зберігати» в них.
> - Житло лише разом із роботою, оренду вираховують із зарплати, борги перед посередником.
> - Немає письмового договору або договору українською, тиск на кшталт «підпиши сьогодні, бо місце зникне».
> - Обіцянки на зразок «**одразу медсестрою**, 4 000 € чистими» без визнання диплома.
> - Контакт лише через месенджери чи сайти знайомств, немає адреси фірми та Impressum.
> - **Шлюб** як «швидке рішення» для перебування чи роботи. Для українок це **не потрібно**: за § 24 у тебе вже є право на перебування.
> - Тобі не дають телефонувати наодинці, контролюють телефон, ізолюють.
>
> **Тоді негайно:**
> 1. **Нічого не підписуй, нічого не плати, не віддавай документи.**
> 2. **Телефонуй** безкоштовно, анонімно, цілодобово, також українською: **Hilfetelefon 08000 116 016**.
> 3. Якщо є небезпека, погрози чи насильство: **поліція 110**.
> 4. Питання щодо договору чи зарплати: [Faire Integration](https://www.faire-integration.de) (безкоштовна консультація кількома мовами).
>
> Консультація **анонімна**. Твоє право на перебування за § 24 **не залежить** від цієї роботи чи агенції.

Добрий знак: державний знак якості [**«Faire Anwerbung Pflege Deutschland»**](https://www.faire-anwerbung-pflege-deutschland.de) (платить роботодавець, медсестра не платить нічого).

### 5. Допомога, безкоштовно та конфіденційно
| Що | Хто | Контакт |
|---|---|---|
| Екстрена ситуація | Поліція / швидка допомога | **110** / **112** |
| Насильство, експлуатація, торгівля людьми, цілодобово, **українською** | Hilfetelefon «Gewalt gegen Frauen» | **08000 116 016** |
| Трудове право, зарплата, договір, кількома мовами | Faire Integration | [faire-integration.de](https://www.faire-integration.de) |
| Підозра на торгівлю людьми чи експлуатацію | KOK e.V. (консультаційні центри по всій країні) | [kok-gegen-menschenhandel.de](https://www.kok-gegen-menschenhandel.de) |
| Визнання професії | Anerkennung in Deutschland / ZSBA | [anerkennung-in-deutschland.de](https://www.anerkennung-in-deutschland.de) |
| Загальна інформація для українців | Уряд Німеччини | [germany4ukraine.de](https://www.germany4ukraine.de) |

Quellen / Джерела: [EU-Verlängerung § 24 (Der Paritätische)](https://www.der-paritaetische.de/alle-meldungen/eu-kommission-und-eu-mitgliedstaaten-einigen-sich-auf-verlaengerung-des-voruebergehenden-schutzes-fuer-gefluechtete-aus-der-ukraine-bis-zum-04-maerz-2028/), [Pflegemindestlohn (Bundesregierung)](https://www.bundesregierung.de/breg-de/aktuelles/mindestlohn-altenpflege-steigt-2216632), [§ 296 SGB III](https://www.gesetze-im-internet.de/sgb_3/__296.html), [Hilfetelefon – Infoblatt Ukraine](https://www.laekh.de/fileadmin/user_upload/Aktuelles/Ukrainehilfe/Hilfetelefon_Infoblatt_gefluechtete_Frauen_Ukraine.pdf), [LAGeSo Berlin – ukrainische Fachkräfte](https://www.berlin.de/lageso/gesundheit/berufe-im-gesundheitswesen/ausbildung-ausserhalb-der-europaeischen-union-drittstaat/information_ukrainische_fachkraefte_deutsch.pdf), [Verzicht auf Gleichwertigkeitsprüfung](https://www.medizin.jobs/magazin/ratgeber/verzicht-gleichwertigkeitspruefung-pflege).

---

## Mitmachen: Übersetzungen prüfen / Допоможіть перевірити переклад

**DE:** Diese App und der Wegweiser sind ehrenamtlich entstanden. Niemand im Team spricht **Deutsch und Ukrainisch** gleichzeitig: Das Ukrainische kommt von einem Übersetzungsmodell und ist noch nicht muttersprachlich geprüft. Gerade Pflege-Fachbegriffe übersetzen Maschinen oft falsch (z. B. „Sondenkost“ oder „nüchtern“), und ein Fehler kann hier Patient:innen gefährden.

Wir suchen **zweisprachige Menschen** (Deutsch + Ukrainisch), am liebsten mit Pflege- oder Medizinerfahrung, und **Vereine, Beratungsstellen und Pflegeschulen**, die mit ukrainischen Pflegekräften arbeiten. Schon 30 Minuten helfen. Was zu prüfen ist:

| Was | Datei |
|---|---|
| Pflege-Glossar, ca. 250 Begriffe DE → UK | [`data/pflege/glossar.tsv`](data/pflege/glossar.tsv) |
| Testsätze aus dem Pflegealltag | [`data/pflege/testset.tsv`](data/pflege/testset.tsv) |
| Der ukrainische Wegweiser oben | [README.md](#довідник-робота-медсестрою-в-німеччині) |
| Die App selbst: Was wird falsch übersetzt? | [Releases](https://github.com/Nileneb/ukde-translator/releases) |

**Tester:innen für Google Play gesucht:** Damit die App aus einer vertrauenswürdigen Quelle kommt, soll sie in den Play Store. Google verlangt dafür einen geschlossenen Test mit mindestens 12 Personen über 14 Tage am Stück. Wir suchen rund 20 Menschen mit Android-Handy und starten, sobald genug zusammen sind. Nötig ist nur die E-Mail-Adresse deines Google-Kontos.

Rückmeldung bitte als [Issue auf GitHub](https://github.com/Nileneb/ukde-translator/issues/new?template=uebersetzung.yml) oder per E-Mail an **bene@linn.games**, gern auch formlos, als Foto oder Liste. Wer möchte, wird hier namentlich als Prüfer:in genannt.

**UK:** Цей застосунок і довідник створені на волонтерських засадах. Ніхто в команді не володіє **одночасно німецькою та українською**: український текст створила програма-перекладач, його ще не перевірили носії мови. Особливо медичні терміни машини часто перекладають неправильно, а помилка тут може зашкодити пацієнтам.

Ми шукаємо **людей, які володіють обома мовами** (німецькою та українською), найкраще з досвідом у медицині чи догляді, а також **громадські організації, консультаційні центри та школи догляду**, що працюють з українськими медсестрами. Навіть 30 хвилин дуже допоможуть. Файли для перевірки — у таблиці вище. **Шукаємо тестувальників для Google Play:** щоб застосунок був із надійного джерела, ми хочемо опублікувати його в Play Store. Для цього Google вимагає закрите тестування: щонайменше 12 людей протягом 14 днів поспіль. Шукаємо близько 20 людей з Android-телефоном і почнемо, щойно наберемо достатньо. Потрібна лише адреса твого Google-акаунта.

Відгуки надсилай через [GitHub](https://github.com/Nileneb/ukde-translator/issues/new?template=uebersetzung.yml) або на **bene@linn.games**, у будь-якій формі: список, фото, кілька речень.

---

## Technik

| Stufe | Engine | Modell | Größe |
|---|---|---|---|
| Übersetzung | CTranslate2 int8 (ruy, NEON) | OPUS-MT tc-big `zle-de` / `de-zle` | 2× 246 MB |
| Sprache → Text | sherpa-onnx (NeMo-Transducer) | Parakeet-TDT 0.6B v3 int8 | 640 MB |
| Sprachende | Silero VAD (sherpa-onnx) | | 0,6 MB |
| Text → Sprache | Piper über sherpa-onnx | `uk_UA-ukrainian_tts`, `de_DE-thorsten` | 134 MB |
| Kamera | Tesseract 5 LSTM | `ukr`, `deu` (tessdata_fast) | 5 MB |

### Messwerte

FLORES-200 devtest, Beam 2. Latenz auf dem Laptop-CPU mit 4 Threads, Batch 1 (`models/eval.py`):

| Modell | Richtung | chrF | BLEU | p50 ms |
|---|---|---|---|---|
| base | uk→de | 46.9 | 16.6 | 83 |
| **tc-big** | uk→de | **56.8** | **27.7** | 261 |
| base | de→uk | 42.4 | 14.5 | 87 |
| **tc-big** | de→uk | **52.9** | **23.7** | 304 |

Galaxy A56 (Exynos 1580), `DeviceBenchmark`:

| Spracherkennung | WER uk | WER de | 3-s-Äußerung |
|---|---|---|---|
| Whisper small q5_1 (verworfen) | ~20 % | ~10 % | ~2.400 ms |
| NeMo FastConformer int8 (133 MB, Option für schwache Geräte) | 16,2 % | 8,9 % | ~100 ms |
| **Parakeet-TDT 0.6B v3 int8** | **9,7 %** | **5,8 %** | **~290 ms** |

Übersetzung auf dem Handy mit 4 Threads und FLORES-Sätzen von ~20 Wörtern: base liegt im Median bei 0,9 s, tc-big bei 1,6–1,9 s. Kurze Alltagssätze brauchen mit tc-big ~350–450 ms. Ein eigenes destilliertes Modell mit Pflege-Wortschatz soll diese Zeit deutlich senken (`models/distill/`).

### Setup
```bash
scripts/setup_android_sdk.sh            # JDK 21, SDK 37.1, NDK r27c, CMake
cd models && uv sync && uv run python convert.py && cd ..
scripts/fetch_device_models.sh          # device-models/ (~1,25 GB) + sherpa-onnx.aar
source scripts/env.sh
cd android && ./gradlew assembleDebug   # Emulator: -Pabis=arm64-v8a,x86_64; Download-URL: -PmodelsUrl=…
adb install -g app/build/outputs/apk/debug/app-debug.apk
../scripts/push_models.sh               # Modelle nach Android/data/games.linn.translator/files/models
./gradlew connectedDebugAndroidTest     # MT, OCR, TTS, TTS→ASR-Rundlauf
```

## Lizenzen

Der Code steht unter **GPL-3.0-or-later** (siehe [LICENSE](LICENSE)). Die App bündelt espeak-ng (über piper-phonemize), das selbst GPL-3.0 ist.

| Komponente | Lizenz |
|---|---|
| OPUS-MT tc-big (Helsinki-NLP) | CC-BY-4.0 |
| Parakeet-TDT 0.6B v3 (NVIDIA) | CC-BY-4.0 |
| Piper-Stimmen `ukrainian_tts`, `thorsten` | CC0 |
| CTranslate2 | MIT |
| sherpa-onnx, Tesseract, SentencePiece | Apache-2.0 |
| piper-phonemize / espeak-ng | GPL-3.0 |
| Silero VAD | MIT |
| Pflege-Wortschatz aus [OPCare](https://github.com/Nileneb/opcare) | AGPL-3.0 (Daten) |
