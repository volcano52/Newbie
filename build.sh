#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
#  J.A.R.V.I.S.  build & run script  (Linux / macOS)
# ─────────────────────────────────────────────────────────────────────────────
set -e

# ── 1. Locate JavaFX ─────────────────────────────────────────────────────────
#  Set JAVAFX_HOME to your JavaFX SDK path, OR let this script try common spots.
if [ -z "$JAVAFX_HOME" ]; then
    for candidate in \
        "$HOME/javafx-sdk/lib" \
        "/opt/javafx-sdk/lib" \
        "/usr/local/javafx-sdk/lib" \
        "$(dirname "$0")/javafx-sdk/lib"
    do
        if [ -f "$candidate/javafx.controls.jar" ]; then
            JAVAFX_HOME="$candidate"
            break
        fi
    done
fi

if [ -z "$JAVAFX_HOME" ]; then
    echo "──────────────────────────────────────────────────────────────────"
    echo " ERROR: JavaFX SDK not found."
    echo ""
    echo " Download JavaFX 21 (or later) from:"
    echo "   https://gluonhq.com/products/javafx/"
    echo ""
    echo " Then either:"
    echo "   a) Unzip it next to this script as  javafx-sdk/"
    echo "   b) Export JAVAFX_HOME=/path/to/javafx-sdk/lib  before running"
    echo "──────────────────────────────────────────────────────────────────"
    exit 1
fi

echo "Using JavaFX at: $JAVAFX_HOME"

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SRC="$SCRIPT_DIR/src"
RES="$SCRIPT_DIR/resources"
OUT="$SCRIPT_DIR/out"

mkdir -p "$OUT"

# ── 2. Compile ────────────────────────────────────────────────────────────────
echo "Compiling…"
javac \
  --module-path "$JAVAFX_HOME" \
  --add-modules javafx.controls,javafx.fxml,javafx.graphics \
  -d "$OUT" \
  "$SRC"/com/jarvis/*.java

# ── 3. Copy resources ─────────────────────────────────────────────────────────
echo "Copying resources…"
cp "$RES"/* "$OUT"/

# ── 4. Run ────────────────────────────────────────────────────────────────────
echo "Launching J.A.R.V.I.S.…"
java \
  --module-path "$JAVAFX_HOME" \
  --add-modules javafx.controls,javafx.fxml,javafx.graphics \
  -cp "$OUT" \
  com.jarvis.Jarvis
