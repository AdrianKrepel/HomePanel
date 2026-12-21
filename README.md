# HomePanel — Panel ścienny Home Assistant (Android 10, tablet 10")

Natywna aplikacja Android (Kotlin + Jetpack Compose) zaprojektowana jako **ciągle działający, domyślny pulpit (Home Launcher / kiosk)** dla tabletu 10" z Androidem 10 (API 29+).

## Co zawiera aplikacja

1. **Wygląd pulpitu zgodny ze wzorem**
   - Ciemne szkło (*glassmorphism*) z ciepłym tłem ambientowym.
   - Lewy pasek nawigacji: **Pulpit**, **Alarm**, **Urządzenia**, **Sceny**, **Więcej**.
   - Przycisk **SOS** w prawym górnym rogu (z potwierdzeniem, wibracją i wysyłką powiadomienia do Home Assistant).
   - **Strona 1 pulpitu**:
     - Karta **Zegar + Pogoda** (duży pionowy zegar, ilustracja pogody, data po polsku, temperatura).
     - Karta **Liczników** (aktywne przełączniki, otwarte rolety, włączone światła — kliknięcie otwiera filtrowaną listę).
     - Karta **Tryb Domu** (złoty gradient: *W domu*, *Noc*, *Poza domem / Alarm*).
     - Siatka **2×2 trybów własnych** (dotknięcie włącza tryb/scenę; długie przytrzymanie pozwala zmienić nazwę i powiązaną encję HA).
     - Karta **Zasłony / Rolety** (szybkie otwieranie/zamykanie + przycisk `...` z suwakiem pozycji).
     - Karta **Sceny** (szybkie uruchomienie ulubionej sceny złotym przyciskiem).
     - Karta **Ściemniacz** (wisząca lampa reagująca na jasność + pasek `Jasność`).
   - **Strona 2 pulpitu** (przesunięcie palcem w lewo): termostaty (+/-), szybkie automatyzacje, status alarmu oraz odczyt czujników obecności.

2. **Integracja z Home Assistant**
   - WebSocket API (`/api/websocket`) — natychmiastowe aktualizacje stanów urządzeń na żywo + automatyczne ponowne łączenie.
   - REST API (`/api/...`) — test połączenia, wywoływanie usług oraz **wysyłanie automatyzacji z tabletu prosto do Home Assistant**.
   - Obsługa połączeń lokalnych `http://` (bez konieczności HTTPS) na Androidzie 10 (`network_security_config.xml`).
   - Wbudowany **tryb demo** — pozwala od razu przetestować cały interfejs bez podawania tokena.

3. **Funkcja Alarmu**
   - Po aktywacji trybu **Poza domem** (z konfigurowalnym opóźnieniem wyjścia) lub **Noc**:
     - **wyłącza wszystkie światła** (`light.turn_off` dla wszystkich encji `light.*`),
     - **obniża temperaturę** na wszystkich termostatach (`climate.set_temperature` do wartości ustawionej w konfiguracji, np. `18.0°C` / `19.5°C`),
     - opcjonalnie **zamyka rolety** i uzbraja centralę `alarm_control_panel.*` w HA.
   - Po **rozbrojeniu kodem PIN** (domyślny PIN: `1234`, do zmiany w zakładce *Więcej*) aplikacja może przywrócić poprzednie temperatury komfortowe.

4. **Tworzenie automatyzacji z poziomu panelu**
   - Zakładka **Sceny → Automatyzacje panelu → Nowa automatyzacja**.
   - Wyzwalacze: harmonogram (godzina), aktywacja/rozbrojenie alarmu, tryb Noc, **wykrycie obecności na tablecie**, zmiana stanu encji HA lub ręczne uruchomienie.
   - Akcje: wyłącz wszystkie światła, ustaw temperaturę, włącz/wyłącz światło (z jasnością), otwórz/zamknij rolety, uruchom scenę HA, włącz/wyłącz przełącznik, uzbrój alarm.
   - Możliwość działania lokalnie na tablecie **oraz** wysyłki do Home Assistant przyciskiem **Wyślij do HA**.

5. **Czujniki tabletu i automatyczne wybudzanie ekranu**
   - Na Androidzie 10 zwykła aplikacja nie może całkowicie wyłączyć podświetlenia i wymusić sprzętowego `wakeUp()` bez uprawnień systemowych, dlatego zastosowano standardowe rozwiązanie paneli ściennych:
     - Po bezczynności ekran przechodzi w niemal czarny **wygaszacz** (`screenBrightness = 0.02`, minimalne zużycie energii i ochrona matrycy).
     - Wykrycie obecności **natychmiast rozjaśnia ekran** za pomocą dostępnych czujników:
       - **czujnik zbliżeniowy** (`TYPE_PROXIMITY`),
       - **czujnik oświetlenia** (`TYPE_LIGHT` — cień/machnięcie ręką lub zapalenie światła),
       - **przednia kamera** (CameraX — lekka analiza różnicy jasności klatek, działa na tabletach bez czujnika zbliżeniowego),
       - **akcelerometr** (dotknięcie obudowy) oraz oczywiście dotknięcie ekranu.

6. **Zawsze na pierwszym planie / Domyślny pulpit**
   - Rejestracja jako `android.intent.category.HOME` (domyślny ekran główny Android).
   - Usługa `KeepAliveService` (foreground service + `PARTIAL_WAKE_LOCK`) utrzymująca ciągłą pracę.
   - Auto-start po restarcie tabletu (`BootReceiver`).
   - Tryb pełnoekranowy immersive sticky (ukryty pasek stanu i przyciski nawigacji).
   - Przechwycenie przycisku *Wstecz* (wraca do Pulpitu zamiast zamykać aplikację).
   - Opcjonalny `DeviceAdminReceiver` do pełnego zablokowania (Lock Task Mode).

7. **Zdalny dostęp przez panel WWW (klikaj w aplikacji z telefonu lub komputera)**
   - Aplikacja uruchamia lekki wbudowany serwer HTTP (domyślnie port `8080`, bez dodatkowych bibliotek).
   - Adres znajdziesz w **Więcej → Zdalny dostęp przez panel WWW**, np. `http://192.168.1.40:8080`.
   - Chroniony kodem **PIN administratora** (domyślnie `1234`, można wyłączyć lub zmienić).
   - Dwa tryby w przeglądarce:
     - **Panel sterowania** — interaktywne kafelki sterujące urządzeniami, trybami domu, alarmem, scenami, automatyzacjami i wygaszaczem.
     - **Ekran tabletu na żywo** — bieżący podgląd ekranu aplikacji (`PixelCopy` JPEG), w który można **klikać bezpośrednio**, wysyłając prawdziwe dotknięcia (`MotionEvent`) do tabletu bez roota!
   - Do dostępu spoza domu zalecane jest połączenie przez VPN (np. Tailscale lub WireGuard) zamiast wystawiania portu bezpośrednio do internetu.

8. **Automatyczna aktualizacja aplikacji (Auto-Updater)**
   - Obsługuje **GitHub Releases** (wystarczy wpisać `użytkownik/repo`) albo własny plik **`version.json`** (np. na Home Assistant `/local/version.json`).
   - Dwa tryby instalacji:
     - **Standardowy** (`FileProvider`) — pobiera APK i otwiera okno instalatora Android.
     - **Cichy bez klikania** (`PackageInstaller.Session`) — gdy tablet ma aktywny tryb **Device Owner**, nowa wersja instaluje się sama i automatycznie restartuje (`UpdateReplacedReceiver`).

---

## Jak uruchomić Auto-Updater krok po kroku

### Najszybciej: jednym skryptem `./scripts/publish-release.sh`

1. Pierwsza konfiguracja (tworzy stały klucz `~/homepanel.jks`, kopiuje/ustawia 4 sekrety GitHub, ustawia `origin` i publikuje pierwszy tag `v1.0.0`):
   ```bash
   cd /Users/adrian/.gemini/antigravity/scratch/HomePanel
   ./scripts/publish-release.sh --setup
   ```
   *(Jeśli masz zainstalowane i zalogowane `gh` CLI, skrypt sam doda wszystkie 4 sekrety na GitHubie; w przeciwnym razie skopiuje base64 do schowka i wypisze link do formularza sekretów.)*
2. Każda kolejna aktualizacja (`v1.0.1`, `v1.0.2`, ...):
   ```bash
   ./scripts/publish-release.sh -m "Opis zmian"
   ```
   Skrypt automatycznie podbija tag, robi commit, wysyła `main` i tag na GitHuba, a GitHub Actions buduje podpisane APK (R8 + `shrinkResources`) oraz `version.json` z sumą **SHA-256** i publikuje **GitHub Release**.

### Opcja 1 (ręczna): GitHub Releases (zalecana — wszystko automatyczne)

1. **Utwórz klucz podpisu (jednorazowo)** — wszystkie aktualizacje *muszą* być podpisane tym samym kluczem:
   ```bash
   keytool -genkeypair -v -keystore homepanel.jks -alias homepanel -keyalg RSA -keysize 2048 -validity 10000
   ```
   Zakoduj go do base64 (macOS):
   ```bash
   base64 -i homepanel.jks | pbcopy
   ```
2. **Wrzuć projekt na GitHuba** (np. `twoj-login/HomePanel`).
3. W repozytorium GitHub przejdź do **Settings → Secrets and variables → Actions → New repository secret** i dodaj 4 sekrety:
   - `RELEASE_KEYSTORE_BASE64` — zawartość ze schowka (base64 pliku `homepanel.jks`),
   - `KEYSTORE_PASSWORD` — hasło do keystore,
   - `KEY_ALIAS` — `homepanel`,
   - `KEY_PASSWORD` — hasło do klucza.
4. **Opublikuj pierwszą wersję tagiem** (np. `v1.0.0`):
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   Workflow [build-apk.yml](.github/workflows/build-apk.yml) sam zbuduje `HomePanel-v1.0.0.apk` + `version.json` i opublikuje je w zakładce **Releases**.
5. **Zainstaluj pierwszą wersję na tablecie** (`adb install -r HomePanel-v1.0.0.apk`).
6. Na tablecie otwórz **Więcej** (PIN domyślnie `1234`) → **Aktualizacje aplikacji (Auto-Updater)**:
   - włącz **Automatycznie sprawdzaj aktualizacje w tle**,
   - w polu **URL version.json lub repo GitHub** wpisz: `twoj-login/HomePanel`,
   - kliknij **Zapisz ustawienia**,
   - kliknij **Zezwól na instalację nieznanych aplikacji** (jeśli nie używasz Device Owner).
7. **Przy każdej kolejnej aktualizacji** (np. `v1.0.1`) po prostu wypchnij nowy tag:
   ```bash
   git add .
   git commit -m "Nowe funkcje"
   git push origin main
   git tag v1.0.1
   git push origin v1.0.1
   ```
   GitHub zbuduje APK + `version.json` (z wyższym `versionCode`), a tablet sam wykryje i pobierze nową wersję!

### Opcja 2: Bez GitHuba (lokalnie przez Home Assistant `/local/`)

1. Skopiuj nowy plik APK i utwórz obok plik `version.json` w folderze Home Assistant `/config/www/homepanel/`:
   ```json
   {
     "versionCode": 10001,
     "versionName": "1.0.1",
     "apkUrl": "http://192.168.1.50:8123/local/homepanel/HomePanel-v1.0.1.apk",
     "changelog": "Opis zmian"
   }
   ```
2. W tablecie w polu URL wpisz: `http://192.168.1.50:8123/local/homepanel/version.json`.

### (Opcjonalnie) Pełna cicha aktualizacja bez dotykania ekranu
Wystarczy jednorazowo włączyć Device Owner przez ADB (na tablecie bez dodanego konta Google):
```bash
adb shell dpm set-device-owner pl.homepanel.app/.kiosk.HomePanelDeviceAdminReceiver
```
Od tego momentu w zakładce **Więcej** zobaczysz **`Device Owner: TAK`**, a każda nowa wersja zainstaluje się i uruchomi ponownie całkowicie bez klikania.

---

## Jak zbudować plik APK

Na tym komputerze nie ma obecnie zainstalowanego Java JDK ani Android SDK, dlatego masz 2 najwygodniejsze opcje:

### Opcja A: Android Studio (najprostsza)
1. Zainstaluj **Android Studio** na macOS.
2. Otwórz folder:
   `/Users/adrian/.gemini/antigravity/scratch/HomePanel`
3. Poczekaj na synchronizację Gradle.
4. Kliknij **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Gotowy plik znajdziesz w `app/build/outputs/apk/debug/app-debug.apk`.

### Opcja B: GitHub Actions (bez instalacji Android Studio)
1. Wrzuć ten folder do repozytorium na GitHubie.
2. Workflow `.github/workflows/build-apk.yml` automatycznie zbuduje `HomePanel-debug-apk` i udostępni go do pobrania w zakładce **Actions**.

---

## Instalacja i konfiguracja na tablecie (Android 10)

1. Skopiuj `app-debug.apk` na tablet lub zainstaluj przez kabel USB:
   ```bash
   adb install -r app-debug.apk
   ```
2. Przy pierwszym naciśnięciu przycisku **Home** wybierz **HomePanel → Zawsze** (lub w aplikacji: *Więcej → Ustaw HomePanel jako domyślny pulpit*).
3. W Home Assistant utwórz token: *Profil → Długotrwałe tokeny dostępu → Utwórz token*.
4. W aplikacji przejdź do **Więcej → Połączenie Home Assistant**:
   - wyłącz *Tryb demo*,
   - wpisz adres, np. `http://192.168.1.50:8123`,
   - wklej token, kliknij **Testuj połączenie**, a następnie **Połącz z HA**.
5. (Opcjonalnie) Pełny tryb kiosku bez możliwości wyjścia (wymaga tabletu bez dodanego konta Google przy aktywacji):
   ```bash
   adb shell dpm set-device-owner pl.homepanel.app/.kiosk.HomePanelDeviceAdminReceiver
   ```
