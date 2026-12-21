#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# HomePanel — Automatyczny skrypt publikacji na GitHub & GitHub Releases
# ==============================================================================
# Użycie:
#   ./scripts/publish-release.sh                  # interaktywne wydanie (auto patch)
#   ./scripts/publish-release.sh --setup          # pierwsza konfiguracja klucza + sekretów + repo
#   ./scripts/publish-release.sh --bump minor     # podbicie minor (np. 1.0.2 -> 1.1.0)
#   ./scripts/publish-release.sh --tag v1.2.0     # konkretny tag
#   ./scripts/publish-release.sh --message "Opis" # opis commita
#   ./scripts/publish-release.sh --yes            # bez pytań interaktywnych
# ==============================================================================

DEFAULT_REPO_URL="https://github.com/AdrianKrepel/HomePanel.git"
KEYSTORE_PATH="${HOME}/homepanel.jks"
KEY_ALIAS="homepanel"
DO_SETUP=false
AUTO_YES=false
BUMP="patch"
CUSTOM_TAG=""
COMMIT_MSG=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --setup) DO_SETUP=true; shift ;;
    --yes|-y) AUTO_YES=true; shift ;;
    --bump) BUMP="${2:-patch}"; shift 2 ;;
    --tag) CUSTOM_TAG="${2:-}"; shift 2 ;;
    --message|-m) COMMIT_MSG="${2:-}"; shift 2 ;;
    *) echo "Nieznana opcja: $1"; exit 1 ;;
  esac
done

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

echo "=== HomePanel Release Publisher ==="
echo "Katalog projektu: $PROJECT_DIR"

# 1. Znajdź keytool (preferuj JDK z Android Studio na macOS)
if [[ -x "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool" ]]; then
  KEYTOOL="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool"
elif command -v keytool >/dev/null 2>&1; then
  KEYTOOL="$(command -v keytool)"
else
  KEYTOOL=""
fi

# 2. Sprawdź / skonfiguruj repozytorium Git i origin
if [[ ! -d ".git" ]]; then
  echo "[1/5] Inicjalizuję repozytorium Git..."
  git init
  git branch -M main
fi

if git remote get-url origin >/dev/null 2>&1; then
  ORIGIN_URL="$(git remote get-url origin)"
  if [[ "$ORIGIN_URL" == *"TWOJ_LOGIN"* ]]; then
    echo "Podmieniam błędny adres origin ($ORIGIN_URL) -> $DEFAULT_REPO_URL"
    git remote set-url origin "$DEFAULT_REPO_URL"
    ORIGIN_URL="$DEFAULT_REPO_URL"
  fi
else
  read -r -p "Podaj URL repozytorium GitHub [$DEFAULT_REPO_URL]: " INPUT_URL
  ORIGIN_URL="${INPUT_URL:-$DEFAULT_REPO_URL}"
  git remote add origin "$ORIGIN_URL"
fi
echo "Remote origin: $ORIGIN_URL"

# Wyciągnij owner/repo z URL
REPO_SLUG="$(echo "$ORIGIN_URL" | sed -E 's#^(https://github\.com/|git@github\.com:)##; s#\.git$##')"
echo "Repozytorium GitHub: $REPO_SLUG"

# 3. Setup klucza podpisu APK i sekretów GitHub (jeśli --setup lub brak ~/homepanel.jks)
if [[ "$DO_SETUP" == true || ! -f "$KEYSTORE_PATH" ]]; then
  if [[ ! -f "$KEYSTORE_PATH" ]]; then
    if [[ -z "$KEYTOOL" ]]; then
      echo "BŁĄD: Nie znaleziono narzędzia keytool. Zainstaluj Android Studio lub JDK 17."
      exit 1
    fi
    echo "[2/5] Tworzę nowy stały klucz podpisu APK: $KEYSTORE_PATH"
    echo "      Zapamiętaj hasło — będzie używane do wszystkich aktualizacji!"
    "$KEYTOOL" -genkeypair -v -keystore "$KEYSTORE_PATH" -alias "$KEY_ALIAS" \
      -keyalg RSA -keysize 2048 -validity 10000
  else
    echo "[2/5] Znaleziono istniejący klucz: $KEYSTORE_PATH"
  fi

  B64_CONTENT="$(base64 -i "$KEYSTORE_PATH" | tr -d '\n')"

  if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
    echo "[3/5] Wykryto zalogowane GitHub CLI (gh) — ustawiam 4 sekrety automatycznie!"
    read -r -s -p "Podaj hasło do keystore ($KEYSTORE_PATH): " KS_PASS
    echo ""
    printf "%s" "$B64_CONTENT" | gh secret set RELEASE_KEYSTORE_BASE64 --repo "$REPO_SLUG"
    printf "%s" "$KS_PASS" | gh secret set KEYSTORE_PASSWORD --repo "$REPO_SLUG"
    printf "%s" "$KEY_ALIAS" | gh secret set KEY_ALIAS --repo "$REPO_SLUG"
    printf "%s" "$KS_PASS" | gh secret set KEY_PASSWORD --repo "$REPO_SLUG"
    unset KS_PASS
    echo "✓ Sekrety GitHub Actions ustawione automatycznie!"
  else
    if command -v pbcopy >/dev/null 2>&1; then
      printf "%s" "$B64_CONTENT" | pbcopy
      echo "[3/5] Skopiowano RELEASE_KEYSTORE_BASE64 do schowka macOS!"
    fi
    echo ""
    echo "Dodaj 4 sekrety na GitHubie (Settings -> Secrets and variables -> Actions):"
    echo "  https://github.com/${REPO_SLUG}/settings/secrets/actions"
    echo "  1) RELEASE_KEYSTORE_BASE64 = (wklej Cmd+V ze schowka)"
    echo "  2) KEYSTORE_PASSWORD       = <Twoje hasło do homepanel.jks>"
    echo "  3) KEY_ALIAS               = ${KEY_ALIAS}"
    echo "  4) KEY_PASSWORD            = <Twoje hasło do homepanel.jks>"
    echo ""
    read -r -p "Naciśnij ENTER gdy sekrety będą dodane (lub Ctrl+C aby przerwać)... " _
  fi
else
  echo "[2/5] Klucz podpisu OK: $KEYSTORE_PATH"
fi

# 4. Wyznacz kolejny tag wersji
git fetch --tags origin >/dev/null 2>&1 || true
LATEST_TAG="$(git tag -l 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -n 1 || true)"

if [[ -n "$CUSTOM_TAG" ]]; then
  NEW_TAG="$CUSTOM_TAG"
elif [[ -z "$LATEST_TAG" ]]; then
  NEW_TAG="v1.0.0"
else
  VER="${LATEST_TAG#v}"
  IFS='.' read -r MAJ MIN PAT <<< "$VER"
  case "$BUMP" in
    major) MAJ=$((MAJ + 1)); MIN=0; PAT=0 ;;
    minor) MIN=$((MIN + 1)); PAT=0 ;;
    *) PAT=$((PAT + 1)) ;;
  esac
  NEW_TAG="v${MAJ}.${MIN}.${PAT}"
fi

echo "[4/5] Poprzedni tag: ${LATEST_TAG:-brak} -> Nowy tag wydania: $NEW_TAG"

# 5. Commit, push gałęzi main i wypchnięcie tagu (uruchomi GitHub Actions!)
if [[ -n "$(git status --porcelain)" ]]; then
  DEFAULT_MSG="Wydanie HomePanel ${NEW_TAG}"
  if [[ -z "$COMMIT_MSG" && "$AUTO_YES" == false ]]; then
    read -r -p "Opis zmian [$DEFAULT_MSG]: " INPUT_MSG
    COMMIT_MSG="${INPUT_MSG:-$DEFAULT_MSG}"
  elif [[ -z "$COMMIT_MSG" ]]; then
    COMMIT_MSG="$DEFAULT_MSG"
  fi
  git add .
  git commit -m "$COMMIT_MSG"
else
  echo "Brak niezapisanych zmian — wypycham istniejący commit i tag $NEW_TAG."
fi

echo "[5/5] Wysyłam gałąź main i tag $NEW_TAG na GitHub..."
PUSH_OUT="$(mktemp)"
if ! git push -u origin main 2>&1 | tee "$PUSH_OUT"; then
  if grep -q "workflow" "$PUSH_OUT"; then
    echo ""
    echo "=================================================================="
    echo "BŁĄD: Token GitHub nie ma uprawnienia 'workflow'!"
    echo "Naprawa (30 s):"
    echo "  1) Otwórz: https://github.com/settings/tokens"
    echo "  2) Zaznacz checkbox 'workflow' przy swoim tokenie i kliknij Update."
    echo "  3) Jeśli tworzysz NOWY token, usuń stary z Keychain:"
    echo "     printf 'protocol=https\nhost=github.com\n' | git credential-osxkeychain erase"
    echo "  4) Uruchom skrypt ponownie:"
    echo "     ./scripts/publish-release.sh --yes"
    echo "=================================================================="
  fi
  rm -f "$PUSH_OUT"
  exit 1
fi
rm -f "$PUSH_OUT"

git tag -f "$NEW_TAG"
git push -f origin "$NEW_TAG"

echo ""
echo "=================================================================="
echo "✓ Gotowe! GitHub Actions buduje teraz podpisane APK i version.json:"
echo "  Postęp:  https://github.com/${REPO_SLUG}/actions"
echo "  Pobierz: https://github.com/${REPO_SLUG}/releases/tag/${NEW_TAG}"
echo ""
echo "W tablecie (Więcej -> Aktualizacje aplikacji) wpisz:"
echo "  ${REPO_SLUG}"
echo "=================================================================="
