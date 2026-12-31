#!/usr/bin/env bash
# בונה את Ludo-Zebra.jar ומריץ את בדיקות המודל.
# הקוד מתקמפל ל-Java 17 (NFR-05), ולכן ה-JAR רץ על כל מחשב עם Java 17 ומעלה.
# צריך JDK 17 ומעלה. אם javac לא נמצא ב-PATH, מגדירים JAVA_HOME לתיקיית ה-JDK.
# עובד ב-macOS, ב-Linux וב-Git Bash ב-Windows. ב-Windows בלי Git Bash: build.bat.
set -euo pipefail
cd "$(dirname "$0")"

BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"

# java ב-Windows מפריד classpath ב-; ובשאר המערכות ב-:
SEP=":"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SEP=";" ;;
esac

# בסיס הנתונים של השאלות (H2, NFR-14). הספרייה נכנסת לתוך ה-JAR, כך שנשאר קובץ הרצה אחד (NFR-08).
H2="lib/h2-2.3.232.jar"
# בדיקות JUnit 5 (מטלה 6, סעיף 2c). רק לבנייה ולבדיקות, לא נכנס ל-JAR.
JUNIT="lib/junit-platform-console-standalone-1.11.4.jar"

rm -rf build
mkdir -p build/classes build/test build/lib

"${BIN}javac" --release 17 -encoding UTF-8 -cp "$H2" -d build/classes $(find src -name '*.java')
cp -r src/View/images src/View/sounds src/View/fonts build/classes/View/

"${BIN}javac" --release 17 -encoding UTF-8 -cp "build/classes${SEP}$H2${SEP}$JUNIT" -d build/test $(find test -name '*.java')
"${BIN}java" -cp "build/classes${SEP}build/test${SEP}$H2" Model.ModelTests

# כל מחלקות ה-JUnit בתיקייה test (מחלקה עם @Test). בדיקה שנכשלת עוצרת את הבנייה.
"${BIN}java" -jar "$JUNIT" execute --class-path "build/classes${SEP}build/test${SEP}$H2" \
  --scan-class-path build/test --disable-banner --disable-ansi-colors --details=tree --details-theme=ascii

# פורסים את H2 לתוך ה-JAR, בלי ה-MANIFEST שלה
(cd build/lib && "${BIN}jar" xf "../../$H2" && rm -f META-INF/MANIFEST.MF)
# Add-Exports: lets MainFrame ask a Mac for its full screen; other systems ignore the line
printf 'Main-Class: Controller.Main\nMulti-Release: true\nAdd-Exports: java.desktop/com.apple.eawt\n' > build/manifest.txt
"${BIN}jar" cfm Ludo-Zebra.jar build/manifest.txt -C build/classes . -C build/lib .
echo "Built Ludo-Zebra.jar"
