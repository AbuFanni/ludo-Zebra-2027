# Ludo Zebra

פרויקט Ludo של קבוצת Zebra, קורס הנדסת תוכנה ואבטחת איכות, אוניברסיטת חיפה.
Java (Swing), ארכיטקטורת MVC בחבילות `Model`, `View` ו-`Controller`.

בסיס הקוד: [Ludo-Griniaris-Game](https://github.com/AlexandrosPlessias/Ludo-Griniaris-Game) של Alexandros Plessias
(רישיון MIT). מה נלקח ומה שונה: [NOTICE.md](NOTICE.md).

## הרצה

- **Windows:** לחיצה כפולה על `run.bat` (או `java -jar Ludo-Zebra.jar`).
- **macOS / Linux:** `./run.sh`.
- צריך Java 17 ומעלה (NFR-05), להורדה: https://adoptium.net. עם Java ישנה יותר מופיעה השגיאה `UnsupportedClassVersionError`.
- ה-JAR משתמש רק בנתיבים יחסיים לתיקייה שלו (NFR-16), ולכן אפשר להעתיק את התיקייה לכל מחשב.
- קובץ ההיסטוריה `History-DataBase.csv` נוצר ליד ה-JAR בסוף המשחק הראשון.
- השאלות נשמרות בבסיס נתונים מוצפן, `questions.mv.db` (H2, מוטמע ב-JAR), שנוצר ליד ה-JAR בהפעלה הראשונה עם
  המאגר ההתחלתי (FR-74). הקובץ מוצפן ב-AES, ולכן בעורך טקסט לא רואים בו שאלות או תשובות (NFR-14). אם הוא חסר
  או פגום, אי אפשר להתחיל משחק בינוני או קשה, ומשחק קל עדיין עובד (FR-43). אין צורך להתקין בסיס נתונים.
  אם המשחק פתוח פעמיים, העותק השני מקבל הודעה שהקובץ תפוס. תיקייה שיש בנתיב שלה `;` לא נתמכת, ומקבלים על זה הודעה.
- קובץ המנהל `admin.dat` מגיע עם הפרויקט וצריך להישאר ליד ה-JAR. **כניסה ראשונה לניהול השאלות:** משתמש `admin`,
  סיסמה `Zebra2027`. בכניסה הראשונה חובה להחליף את הסיסמה (FR-63). בקובץ נשמרים רק salt וגיבוב, בלי הסיסמה
  (NFR-13). אם הקובץ חסר או פגום, אי אפשר להיכנס לניהול, ולא נוצר מנהל חדש במקומו (FR-67).
- **למפתחים:** החלפת סיסמה כשמריצים את המשחק מתיקיית הפרויקט משנה את `admin.dat` שבפרויקט, ואז T11.15 (שבודקת
  שהקובץ שמגיע עם הפרויקט דורש החלפת סיסמה) נכשלת. מחזירים אותו עם `git checkout admin.dat`, ולא עושים לו commit.

## בנייה

- **Eclipse:** File → Import → Existing Projects into Workspace, ובוחרים את התיקייה. מקורות ב-`src`, בדיקות ב-`test`.
  הרצה: `Controller.Main`. ייצוא JAR: File → Export → Runnable JAR file, עם "Extract required libraries into
  generated JAR" (כדי ש-H2 ייכנס לתוך ה-JAR). `.classpath` כבר כולל את `lib/h2-2.3.232.jar`.
- **שורת פקודה:** צריך JDK 17 ומעלה. `./build.sh` (macOS, Linux, Git Bash) או `build.bat` (Windows)
  מקמפל ל-Java 17, מריץ את בדיקות המודל ואת בדיקות ה-JUnit, ובונה את `Ludo-Zebra.jar`.
  אם `javac` לא ב-PATH, מגדירים קודם `JAVA_HOME` לתיקיית ה-JDK.
- **בדיקות JUnit 5 (מטלה 6, סעיף 2c):** מחלקות ה-JUnit יושבות ב-`test/Model`, ליד שאר הבדיקות (בדיקות של המסכים ב-`test/View`, ושל המשחק ב-Wi-Fi ב-`test/Network`), ושמן נגמר ב-`Test`
  (למשל `AdminAccountTest`). `build.sh` ו-`build.bat` מריצים אוטומטית כל מחלקה עם `@Test`, ובדיקה שנכשלת עוצרת את
  הבנייה. כדי להוסיף מחלקה פשוט יוצרים אותה שם. ב-Eclipse: קליק ימני על המחלקה → Run As → JUnit Test.
  הספרייה `lib/junit-platform-console-standalone-1.11.4.jar` משמשת רק לבדיקות ולא נכנסת ל-`Ludo-Zebra.jar`.
- **בדיקות מערכת (NFR-02 עד NFR-04):** אחרי הבנייה, `./system-checks.sh` (או `system-checks.bat`) מריץ את
  `Ludo-Zebra.jar` בתיקייה נקייה עם 512MB זיכרון, משחק לבד שתיים-שלוש דקות (לא ללחוץ בינתיים, והמחשב צריך להישאר ער: אם הוא נרדם באמצע, הבדיקה נכשלת עם "a window stayed open for 20 seconds"; ב-Mac אפשר `caffeinate -i ./system-checks.sh`), ומודד: הפעלה עד מסך הפתיחה,
  לוח חדש, תוצאת הטלה, פתיחת חלון שאלה או הפתעה, מסך היסטוריה עם 5,000 משחקים, זיכרון ודיסק. התוצאה נשמרת
  ב-`build/syscheck/app/system-checks-result.txt`. בדיקות הזמן של הלוגיקה (`SystemChecksTest`) רצות בכל build.

## מבנה הקוד וחלוקה לפי ה-SDP

כל אחד מושך את הקבצים של המשימות שלו לענף משלו ופותח PR, כך שהתרומה נרשמת לו ב-GitHub.

| חבילה | קבצים | דרישות | אחראי |
| --- | --- | --- | --- |
| `View` | `MainFrame`, `MainMenuPanel`, `GameSetupPanel`, `PlaceholderPanel`, `Dialogs`, `UiTheme` | FR-01 עד FR-06 | נור |
| `Model` / `View` / `Controller` / `test` | `Language`, `Texts`, `English`: בחירת שפה במסך ההגדרות (עברית, אנגלית וערבית), כיוון המסכים לפי השפה ומסך הסיום בעיצוב החדש, `LanguageTest`, `LanguageScreensTest` (JUnit 5, JU-N23 עד JU-N33, JU-N35) | בונוס, מטלה 7 | נור |
| `Model` / `test` | `Arabic`: הטקסטים בערבית, `ArabicTest` (JUnit 5, JU-A01 עד JU-A07) | בונוס, מטלה 7 | נימר |
| `Network` / `test` | `RoomCode`, `Connection`, `Room`, `Host`, `Guest`, `OnlineGame`: הבסיס של משחק בכמה מחשבים באותו Wi-Fi (הסבר ב-`src/Network/README.md`), `RoomTest`, `OnlineGameTest` (JUnit 5, JU-W68 עד JU-W81, JU-W88, JU-W90 עד JU-W103) | בונוס, מטלה 7 | וסים |
| `View` / `Controller` / `test` | `RoomPanel`, `GameMode`, `CodeField`, `RoomController`: פתיחת חדר והצטרפות לחדר במסך "משחק חדש", ויציאה של שחקן בזמן שחלון פתוח, `RoomPageTest` (JUnit 5, JU-R01 עד JU-R11) | בונוס, מטלה 7 | נימר, וסים |
| `Model` / `View` / `Controller` / `test` | `Settings`, `SettingsPanel`, `VolumeSlider`, `Song`, `SettingsController`: מסך ההגדרות, `SettingsTest`, `SettingsPageTest` (JUnit 5, JU-W43 עד JU-W52) | בונוס, מטלה 7 | וסים |
| `View` / `test` | `PageTransition`: מעבר חלק בין המסכים, `PageTransitionTest` (JUnit 5, JU-W36 עד JU-W42) | בונוס, מטלה 7 | וסים |
| `View` / `test` | `BoardArt`, `DieArt`, `DiceTray`, `ClockFace`, `Plaque`, `MovesPanel`, `GameArt`: מסך המשחק החדש, `GameScreenTest`, `SurpriseDiceTest` (JUnit 5, JU-W56 עד JU-W65) | בונוס, מטלה 7 | וסים |
| `test` | `PawnPressTest`: לחיצה על כלי (JUnit 5, JU-W53 עד JU-W55, JU-W67) | מטלה 7 | וסים |
| `Controller` | `Main`, `MainController`, `SetupController` | FR-01, FR-02 | נור |
| `Model` | `Player`, `PlayerColor`, `GameSettings`, `GameSetupValidator`, `SetupValidationResult` | FR-04 עד FR-08 | נימר |
| `Model` | `Difficulty`, `Position`, `Board`, `BoardBuilder`, `Square` והיורשים, `SquareKind`, `SquareFactory`, `QuestionLevel` | FR-09 | נימר |
| `View` | `BoardPanel`, `GameScreenPanel`, `Images` | FR-12, FR-13, FR-23 (סימון) | מוחמד |
| `Model` | `Game`, `GamePhase`, `Pawn`, `Move`, `MoveResult`, `RollResult`, `GameListener`, `Die`, `StepDie` | FR-15, FR-19 עד FR-23 | וסים |
| `Model` | `LandingSequence` (Template Method) והיורשים שלה ב-`Game` וב-`SurpriseHandler` | FR-17, FR-19, FR-24, FR-27, FR-29 (US-6) | נימר |
| `Model` | `DiceSet`, `PlainDice`, `DiceDecorator`, `BoostDecorator`, `UltraBoostDecorator`, `DiceRoll`, `BoostDie`, `UltraBoostDie` | FR-14 עד FR-18 (US-5) | וסים |
| `Controller` | `GameController` | חיבור מסך המשחק למודל | מוחמד, וסים |
| `Model` / `View` / `Controller` | `Question`, `AnswerCheck`, `AnswerResult`, `QuestionFactory`, `QuestionDeck`, `QuestionRepository`, `QuestionFileException`, `DefaultQuestions`, `QuestionDialog`, שלב השאלה ב-`Game` וב-`GameController` | FR-38 עד FR-43, FR-74 (US-7) | מוחמד |
| `Model` | השאלות של המאגר ההתחלתי ב-`DefaultQuestions`, לפי הכותבים: נימר 1–8 ו-51–52, מוחמד 9–16, נור 17–23 ו-31–40, וסים 24–30 ו-41–50 | FR-74; מטלה 6 סעיף 5 | כל אחד לשאלות שלו |
| `Model` / `View` / `Controller` | `SurpriseHandler` (כל לוגיקת ההפתעות), `SurpriseEvent`, `SurpriseDeck`, `SurpriseResult`, `SurpriseDialog`, `SurpriseArt`, `GameOverPanel`, נקודות חיבור קטנות ב-`Game` ושלב ההפתעה ב-`GameController`, מסך הסיום ב-`MainController` | FR-44 עד FR-54, NFR-11 חלק 2 (US-8, US-9) | נור |
| `Model` | `AdminAccount`, `AdminFileException`, הקובץ `admin.dat` | FR-61 עד FR-65, FR-67, NFR-13 (US-11, הלוגיקה) | נור |
| `Model` | בסיס הנתונים המוצפן ב-`QuestionRepository`, `lib/h2-2.3.232.jar` | NFR-14, FR-73 (US-11) | נור |
| `Model` / `View` / `Controller` | `QuestionBank` (כללי המאגר), `AdminController`, `AdminLoginPanel`, `ChangePasswordPanel`, `QuestionWizardPanel`, `QuestionFormPanel`, `AdminFormPanel`, `TextDirection` | FR-61 עד FR-73 (US-11, המסכים: כניסה, החלפת סיסמה, טבלת השאלות, הוספה, עריכה ומחיקה) | וסים |
| `Model` / `View` / `Controller` | `HistoryRepository`, `GameRecord`, `HistoryPanel`, `HistoryController` | היסטוריה ב-CSV (מעבר לאיטרציה 1) | כולם |
| `Model` / `View` / `Controller` | `HistoryQuery`, `HistoryColumn`, `HistoryLoadResult`; סינון, מיון, שורות פגומות, כתיבה בטוחה ו"נסה שוב" ב-`HistoryRepository`, `HistoryPanel` ו-`HistoryController` | FR-57 עד FR-60, NFR-12 (US-10) | נימר |
| `Model` / `Controller` | כלל מסלול הבית ב-`Game.computeLegalMoves`, אותו כלל אחרי הפתעת UltraBoost ב-`SurpriseHandler`, וההסבר ב-`GameController` | FR-16, FR-24 | וסים |
| `View` / `Controller` | `MenuCard`, `WideCardPanel`, `FormStyle`, `ColourSlider`, ושינויים בשאר המסכים: עיצוב אחד לכל המסכים, מסך מלא, הודעות שגיאה בזמן ההקלדה ופודיום מלא במסך הסיום | FR-01, FR-03 עד FR-06, FR-54 | וסים |
| `View` / `Controller` | `Sound`, `SoundPlayer`, `SoundMixer`, `SoundButton`, `SoundController`, הקבצים ב-`View/sounds`: צלילי המשחק וכפתור ההשתקה | בונוס, מטלה 7 | וסים |
| `Model` / `Controller` | `ComputerPlayer` (הבחירות של המחשב), הרמה הקלה והבינונית (`RandomStrategy`, `SimpleStrategy`), `Game.getPlayerToAct`, והתור של המחשב ב-`GameController` | משחק נגד המחשב: בונוס, מטלה 7 | מוחמד |
| `Model` / `View` / `Controller` | `MoveStrategy` (תבנית Strategy: מחלקה לכל רמה), הרמה הקשה `ExpectiMaxStrategy`, אחוזי התשובות לפי רמת השאלה, "אדם" או "מחשב" בכל שורה (`GameSetupPanel`, `GameSetupValidator`), וחלון השאלה כשהמחשב עונה (`QuestionDialog.watch`) | משחק נגד המחשב: בונוס, מטלה 7 | וסים |
| `test` | `ComputerPlayerTest` (JUnit 5, JU-M18 עד JU-M27, JU-M35 עד JU-M37, JU-W82 עד JU-W84), `ComputerGameTest` (JUnit 5, JU-M28 עד JU-M34, JU-M38 עד JU-M40, JU-W85 עד JU-W87, JU-W89) | משחק נגד המחשב: בונוס, מטלה 7 | מוחמד, וסים |
| `Model` / `View` / `Controller` | `QuestionStat`, `QuestionStatsPanel`, ספירת התשובות ב-`QuestionRepository`: סטטיסטיקת השאלות למנהל | בונוס, מטלה 7 | נור |
| `test` | `QuestionStatsTest` (JUnit 5, JU-N13 עד JU-N22) | סטטיסטיקת השאלות: בונוס, מטלה 7 | נור |
| — | `build.sh`, `build.bat`, `run.bat`, `run.sh` | NFR-08 (JAR שרץ על כל מחשב) | וסים (Scrum master) |
| `test` | `ModelTests` | בדיקות יחידה | כל אחד לחלק שלו |
| `test` | `AdminAccountTest` (JUnit 5, JU-N01 עד JU-N12) | FR-61 עד FR-65, FR-67, NFR-13; מטלה 6 סעיף 2c | נור |
| `test` | `DiceDecoratorTest` (JUnit 5, JU-W01 עד JU-W12) | FR-15 עד FR-17, FR-20 (US-5, תבנית Decorator); מטלה 6 סעיף 2c | וסים |
| `test` | `GameOverLayoutTest` (JUnit 5, JU-W13 עד JU-W15): הפודיום והכפתורים במסך הסיום נשארים בגודל מלא עם שורת השמירה | FR-54, FR-57 | וסים |
| `test` | `SoundEventsTest`, `SoundMixerTest`, `SoundButtonTest` (JUnit 5, JU-W16 עד JU-W35, JU-W66) | צלילי המשחק: בונוס, מטלה 7 | וסים |
| `test` | `HistoryQueryTest` (JUnit 5, JU-H01 עד JU-H17), `HistorySaveTest` (JUnit 5, JU-S01 עד JU-S08) | FR-57 עד FR-60, NFR-12 (US-10); מטלה 6 סעיף 2c | נימר |
| `test` | `SystemChecksTest` (JUnit 5, JU-P01 עד JU-P05), `Perf.SystemChecks`, `system-checks.sh`, `system-checks.bat` | NFR-02, NFR-03, NFR-04 | נימר (Scrum master) |
| — | הרצת JUnit ב-`build.sh` וב-`build.bat`, `lib/junit-platform-console-standalone-1.11.4.jar` | מטלה 6 סעיף 2c | נור |
| `test` | `BoostDiceTests`, `MultiplierRuleTests`, `MultiplierGameTests` (35 בדיקות) | FR-14 עד FR-18, FR-20, NFR-11 (60,000 הטלות לכל קובייה) | וסים |
| `test` | `QuestionTests` (T8.01 עד T8.26) | FR-38 עד FR-43, FR-74 | מוחמד |
| `test` | `SurpriseTests` (T9.01 עד T9.27) | FR-44 עד FR-54, NFR-11 (10,000 הגרלות) | נור |
| `test` | `AdminAccountTests` (T11.01 עד T11.15) | FR-61 עד FR-65, FR-67, NFR-13 | נור |
| `test` | `LandingSequenceTests` (T13.01 עד T13.06) | FR-17, FR-24, FR-27, FR-29 | נימר |
| `test` | `QuestionDatabaseTests` (T11.16 עד T11.22), עדכון T8.10–T8.15 לבסיס הנתונים | NFR-14, FR-43, FR-73 | נור |
| `test` | `QuestionBankTests` (T12.01 עד T12.15) | FR-69 עד FR-73 | וסים |
| `test` | `PawnAnimationTest` (JUnit 5, JU-M01 עד JU-M17): תנועת הכלי ב-`BoardPanel`, שורות המצב ב-`GameScreenPanel`, ויציאה בזמן תנועה ב-`MainController` | FR-28, NFR-06 (US-12); מטלה 6 סעיף 2c | מוחמד |

## תבניות עיצוב

- **MVC:** המודל לא מכיר את Swing. ה-View מצייר ומדווח על לחיצות, וה-Controller מחליט מה קורה.
- **Observer:** `Game` מודיע ל-`GameListener` (ה-`GameController`) על הטלה, מהלך, תור וסיום, וגם על הפתעה
  שהוגרלה, אירוע שבוצע ותור שדולג. מסך הסיום (`GameOverPanel`) מתמלא מההודעה `onGameOver`, בלי שהמודל
  מכיר אותו.
- **Strategy (הפתעות):** `SurpriseDeck` מקבל את מקור האירועים ואת קוביית ה-UltraBoost מבחוץ. במשחק האירוע מוגרל
  לפי האחוזים (FR-44), ובבדיקות קובעים אירוע וקובייה כדי לבדוק כל אירוע לבד.
- **Factory Method:** `SquareFactory` יוצר את סוג המשבצת הנכון, ו-`BoardBuilder.build(difficulty)` יוצר את הלוח
  לפי רמת הקושי (המקום שה-SDP הגדיר ליצירת לוח לפי רמה). `QuestionFactory.forLevel(level)` מחזיר יוצר שאלות
  לכל רמה; כל שאלה (מהקובץ, מהמאגר ההתחלתי ובהמשך מאשף המנהל) נוצרת ונבדקת רק דרכו.
- **Builder:** `BoardBuilder` בונה את הלוח של כל רמה שלב אחר שלב.
- **Strategy:** `Die` מאפשר להחליף קובייה (רגילה, Boost, UltraBoost, או קבועה בבדיקות).
- **Decorator:** `DiceSet` הוא הקוביות של הטלה אחת. `PlainDice` היא קוביית הצעדים לבד, ו-`BoostDecorator`
  ו-`UltraBoostDecorator` עוטפות אותה ומוסיפות את קוביית המקדם של הרמה (FR-15, FR-16). `Game` קורא רק ל-`roll()`
  ולא יודע אילו קוביות יש בפנים.
- **Template Method:** `LandingSequence.run()` הוא `final` וקובע סדר אחד לכל תזוזה של כלי: הזזה, אכילה (FR-29), משבצת
  שאלה או הפתעה (FR-27), הגעה לבית, סיום משחק ומעבר תור. כל סוג תזוזה ממלא רק את מה ששונה בו: `MoveLanding` (מהלך
  אחרי הטלה) ו-`AnswerLanding` (אחרי תשובה) ב-`Game`, ו-`BackLanding` (אחורה אחרי הפתעה) ב-`SurpriseHandler`.
- **Repository:** `HistoryRepository` מסתיר את פורמט קובץ ה-CSV משאר המערכת, ו-`QuestionRepository` את בסיס
  הנתונים של השאלות. כשעברנו מקובץ טקסט לבסיס נתונים מוצפן (איטרציה 3), שום קוד מחוץ ל-`QuestionRepository` לא
  השתנה.

## מה עובד

### איטרציה 1

- מסך פתיחה, ניווט, ואישור לפני יציאה מהמשחק או מהתוכנה.
- הגדרת משחק: 2 עד 4 שחקנים, רמה, שם וצבע, עם שגיאה ליד כל שדה.
- שלושת הלוחות: 52 משבצות בקל, ועוד 64 בבינוני, ועוד 64 ו-72 בקשה, עם משבצות חץ.
  משבצות ההגנה, השאלה וההפתעה מוגרלות בכל משחק (4/8/12 הגנה, 0/6/9 שאלות, 0/2/3 הפתעות).
- קוביית צעדים, יציאה ב-6, תור נוסף ב-6, ביטול 6 שלישי, אכילה, משבצות מוגנות,
  Double Block, כניסה לבית בתוצאה מדויקת, סיום ודירוג.
- סימון הכלים שיכולים לזוז, מסגרת על משבצת היעד, והסבר כשבוחרים כלי שלא יכול לזוז.
- שמירת המשחק ב-CSV לפי התבנית של הקורס, ומסך היסטוריה.

### איטרציה 2

- קוביות Boost ו-UltraBoost ברמה הבינונית והקשה: מספר הצעדים הוא קוביית הצעדים כפול (המקדם פחות 1),
  וחוקי ה-6 עובדים עם כל מקדם (US-5, FR-14 עד FR-18).
- כניסה מדויקת לבית, אכילה, משבצות מוגנות ו-Double Block בכל הרמות (US-6).
- שאלה על משבצת `?`: תשובה נכונה מקדמת את הכלי 1, 2 או 3 צעדים לפי רמת השאלה, ותשובה שגויה מחזירה אותו
  אחורה (US-7, FR-38 עד FR-43).
- אירועי הפתעה על משבצת `!` לפי האחוזים, עם חלון הפתעה (US-8, FR-44 עד FR-52).
- מסך סיום עם המנצח, הדירוג, זמן המשחק והרמה (US-9, FR-53, FR-54).

### איטרציה 3

- מסך ההיסטוריה מסנן לפי רמה וממיין לפי כל עמודה; שורה פגומה בקובץ מדולגת עם הודעה; השמירה בטוחה, ואם היא
  נכשלת אפשר לנסות שוב (US-10, FR-57 עד FR-60, NFR-12).
- ניהול שאלות עם הרשאת מנהל: כניסה עם שם משתמש וסיסמה, חסימה אחרי 3 סיסמאות שגויות, החלפת סיסמה בכניסה
  הראשונה, ואשף שבו רואים את כל השאלות ומוסיפים, עורכים ומוחקים שאלה (US-11, FR-61 עד FR-73).
- השאלות בבסיס נתונים מוצפן (H2), עם מאגר התחלתי של 52 שאלות: 17 קלות, 19 בינוניות ו-16 קשות
  (FR-73, FR-74, NFR-14).
- הכלי זז על הלוח משבצת אחרי משבצת, עד 0.3 שניות לצעד (US-12, FR-28).
- כלל מסלול הבית: כלי שכבר נמצא במסלול הבית זז לפי קוביית הצעדים בלבד.
- עיצוב חדש לכל המסכים: כרטיס אחד במרכז מסך כהה, מסך מלא, שגיאות בזמן ההקלדה במסך ההגדרה, ופודיום מלא
  במסך הסיום.
- 234 בדיקות JUnit 5 שרצות בכל בנייה, ובדיקות מערכת על ה-JAR (NFR-02 עד NFR-04).

### מטלה 7 (בונוסים)

- משחק נגד המחשב, בשלוש הרמות: במסך "משחק חדש" בוחרים בכל שורה "אדם" או "מחשב", ואפשר לשחק בכל שילוב: אדם אחד עם
  מחשב אחד עד שלושה, שניים עם אחד או שניים, ושלושה עם אחד. המחשבים לא משחקים יחד: כל אחד משחק נגד כולם, עם אותם חוקים
  ואותן קוביות. ברמה הקלה המחשב בוחר מהלך חוקי באקראי; בבינונית הוא מעדיף לאכול, להיכנס לבית ולצאת מהטירה; ובקשה הוא
  מסתכל תור אחד קדימה (ExpectiMax): לכל מהלך הוא עובר על כל תוצאות הקוביות של השחקן הבא, ובוחר את המהלך עם הממוצע הטוב
  ביותר. הוא עונה נכון על 80%, 70% ו-50% מהשאלות הקלות, הבינוניות והקשות במשחק בינוני, ועל 100%, 90% ו-80% במשחק קשה.
  השאלה מוצגת גם כשהמחשב עונה, והתשובות שלו לא נספרות בסטטיסטיקת השאלות.
- משחק בכמה מחשבים באותו Wi-Fi, 2 עד 4 שחקנים, בשלוש הרמות: במסך "משחק חדש" שחקן אחד בוחר "פתיחת חדר" ומקבל קוד של
  28 ספרות, והאחרים בוחרים "הצטרפות לחדר" ומקלידים אותו. כשכולם בפנים המשחק נפתח בכל המחשבים, וכל שחקן משחק רק
  בתורו. מי שפתח את החדר יכול להתחיל גם בלי לחכות לכולם, ולתת למחשב לשחק במקומות הפנויים. אם החיבור של שחקן נותק, המשחק עוצר ומחכה לו עד דקה, ומי שפתח את החדר יכול לא לחכות. שחקן שחוזר, לבד או עם אותו קוד ואותו שם, ממשיך מאותו מקום; אחרת המחשב משחק במקומו. אם מי שפתח את החדר יוצא, משחק של שלושה או ארבעה נגמר, ובמשחק של שניים השחקן שנשאר ממשיך נגד המחשב. אם Windows שואל, צריך לאשר ל-Java גישה לרשת, ו-VPN צריך להיות כבוי.
- שלוש שפות: עברית, אנגלית וערבית. בוחרים במסך ההגדרות, והמשחק עובר מיד לשפה, כולל כיוון המסכים, ושומר את הבחירה לפעם
  הבאה. השאלות נשארות בשפה שבה נכתבו. ב-Wi-Fi כל שחקן יכול לשחק בשפה אחרת.
- סטטיסטיקת שאלות למנהל: מסך שנפתח בכפתור "סטטיסטיקה" בניהול השאלות, ומראה לכל שאלה כמה פעמים נשאלה, כמה ענו נכון, מה אחוז ההצלחה,
  והאם הוא מתאים לרמה שלה. שאלות שהרמה שלהן לא מתאימה ("קשה מהצפוי" או "קלה מהצפוי") מופיעות ראשונות ובצבע, כדי
  שהמנהל יבדוק אותן. קובעים רק אחרי 5 תשובות לפחות. הנתונים נשמרים בבסיס הנתונים המוצפן, והמנהל יכול לאפס אותם.
- צלילים במשחק: הטלת קוביות, צעד של כלי, יציאה מהטירה, אכילה, שאלה, תשובה נכונה ושגויה, הפתעה והגעה לבית. מנגינת רקע
  בכל המסכים, חלשה יותר בזמן משחק. בתפריט: צלילים לכפתורים, לקוביות וללוגו. כפתור הרמקול
  בפינה השמאלית העליונה של כל מסך משתיק ומפעיל הכול. במחשב בלי רמקולים המשחק עובד כרגיל, בלי צלילים.
- מעבר חלק בין המסכים.
- מסך משחק חדש: לוח מודפס, כלי זברה וקוביות תלת-ממד שמתגלגלות, ותנועה קטנה שמראה מה עושים עכשיו. העכבר על משבצת מיוחדת מסביר אותה.
- מסך הגדרות: עוצמת הצלילים והמוזיקה, שיר הרקע (שני שירים), מהירות הכלים ואנימציות. ההגדרות נשמרות בקובץ
  `settings.properties` ליד המשחק.

## מצב הפרויקט

- שלוש האיטרציות נעשו. הקוד שמוגש באיטרציה 3 הוא `main` אחרי PR #37 עד #39 (commit `9b9fb52`), וכל 274 בדיקות
  המודל וכל 74 בדיקות ה-JUnit עוברות עליו.
- קובצי ההגשה של איטרציה 3 נמצאים ב-`docs`: `iteration3_Zebra.zip`, `iteration3_report_Zebra.pdf`,
  `iteration3_tests_Zebra.pdf` ו-`iteration3_scrumReport_Zebra.xlsx`.
- מטלה 7 (בונוסים) נעשתה. הקוד שמוגש הוא `main` אחרי PR #44 עד #57, וכל 274 בדיקות המודל וכל 234 בדיקות ה-JUnit
  עוברות עליו.

## כלים

- נימר נעזר ב-Claude במשימות שלו באיטרציות 1 עד 3: הגדרת המשחק, הלוח, האכילה והיציאה מהטירה, סדר הנחיתה (Template Method), היסטוריית המשחקים והשמירה הבטוחה (US-10), בדיקות המערכת (NFR-02 עד NFR-04), הבדיקות והתיעוד. כל הקוד נבדק והורץ לפני המיזוג.
- נור נעזר בכלי הבינה המלאכותית Claude של Anthropic בכתיבת החלקים שלו: מסכי הפתיחה וההגדרה, העיצוב של Zebra, ההפתעות ומסך הסיום, חשבון המנהל ובסיס הנתונים המוצפן של השאלות (US-11), הבדיקות והתיעוד, ובמטלה 7: סטטיסטיקת השאלות למנהל, השפות, מסך הסיום בעיצוב החדש והבדיקות שלהם. כל הקוד נבדק והורץ לפני המיזוג.
- וסים נעזר ב-Claude במשימות שלו: קוביות המקדם (US-5), מסכי המנהל ואשף השאלות (US-11), כלל מסלול הבית, העיצוב החדש של המסכים ומסך הסיום, הערות בקוד, בדיקות וקבצי ההגשה,
  ובמטלה 7: הצלילים, המעברים בין המסכים, מסך ההגדרות, מסך המשחק החדש והרמה הקשה של המחשב. הכלים והמגש במסך המשחק נבנו ב-Blender. כל הקוד נבדק והורץ לפני המיזוג.
- מוחמד נעזר ב-Claude בתנועת הכלי משבצת אחרי משבצת (US-12) ובבדיקות שלה, בסקירת ה-PRs ובבדיקות שהריץ עליהם,
  בקבצי ההגשה של איטרציה 3: הדוח, דיווח ה-SCRUM, קובץ הבדיקות וה-ZIP, ובמשחק נגד המחשב ובבדיקות שלו (מטלה 7). כל הקוד נבדק והורץ לפני המיזוג.
- בסיס הקוד: Ludo-Griniaris-Game (רישיון MIT), ראו `NOTICE.md`.
- כל חבר צוות מוסיף כאן את הכלים שבהם השתמש.
