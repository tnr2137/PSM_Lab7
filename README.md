# Programowanie Systemów Mobilnych - Konspekt 7: Protokół HTTP - część I

Sprawozdanie z wykonania laboratorium dotyczącego pobierania danych pogodowych z serwisu **OpenWeather** z wykorzystaniem protokołu **HTTP (HTTPS)**, języka **Kotlin** oraz interfejsu **Jetpack Compose**.

---

## 📌 Cel i zakres projektu

Celem projektu jest utworzenie dwuekranowej aplikacji mobilnej umożliwiającej pobieranie i wyświetlanie aktualnych informacji o pogodzie dla wpisanego przez użytkownika miasta.

### Główne wymagania projektu:
1. **Zadanie 1. Zapytanie HTTP GET**:
   - Przekazanie nazwy miasta z pierwszego ekranu do drugiego przy użyciu `Intent`.
   - Dodanie uprawnienia `android.permission.INTERNET` w `AndroidManifest.xml`.
   - Zbudowanie bezpiecznego zapytania pod adres `https://` z kodowaniem nazwy miasta (`URLEncoder.encode`).
   - Przechowywanie klucza API w pliku `local.properties` i przekazanie go do kodu poprzez wygenerowaną klasę `BuildConfig`.
   - Wykonywanie połączeń sieciowych na wątku roboczym (`Dispatchers.IO`) przy użyciu `HttpURLConnection` z limitami czasowymi (timeout).
   - Parsowanie odpowiedzi JSON przy użyciu `JSONObject` (pobranie temperatury, opisu pogody oraz co najmniej 3 dodatkowych parametrów).

2. **Zadanie 2. Obsługa stanów i błędów**:
   - Prezentacja stanu ładowania (`CircularProgressIndicator`) na drugim ekranie.
   - Identyfikacja i odrębna obsługa różnych sytuacji błędnych:
     - Kod **404**: Błędna nazwa miasta.
     - Kod **401**: Odrzucony/nieprawidłowy klucz API.
     - Wyjątek **`IOException`**: Brak połączenia z siecią lub przekroczony czas oczekiwania.
     - Wyjątek **`JSONException`**: Odpowiedź w nieoczekiwanym kształcie.
   - W przypadku błędu automatyczny powrót na pierwszy ekran z przazaniem przyczyny i wyświetleniem komunikatu pod polem tekstowym (`OutlinedTextField` z `isError = true`).

3. **Zadanie 3. Zapamiętywanie ostatniego miasta**:
   - Wczytywanie zapamiętanego miasta z `SharedPreferences` przy uruchamianiu aplikacji.
   - Zapis miasta do `SharedPreferences` wyłącznie po **udanym** zapytaniu (dzięki czemu niepoprawne nazwy lub literówki nie są zapamiętywane).

---

## 📱 Zrzuty ekranu aplikacji

| 1. Ekran wprowadzania miasta | 2. Ekran ładowania danych |
| :---: | :---: |
| ![Ekran wprowadzania](screenshots/input_screen.png) | ![Ekran ładowania](screenshots/loading_screen.png) |

| 3. Wyświetlenie wyników pogody | 4. Obsługa błędu (np. nieistniejące miasto 404) |
| :---: | :---: |
| ![Ekran pogody](screenshots/weather_screen.png) | ![Ekran błędu](screenshots/error_screen.png) |

---

## 🛠 Struktura i architektura kodu

Project składa się z następujących kluczowych plików:

- **`local.properties`**: Przechowywanie klucza `OPENWEATHER_API_KEY=tu_wpisac_klucz` (plik jest wykluczony w `.gitignore`, co chroni klucz przed trafieniem do repozytorium).
- **`app/build.gradle.kts`**: Konfiguracja włączenia `buildConfig = true` i odczytu klucza z `local.properties`.
- **`AndroidManifest.xml`**: Wpis uprawnienia `<uses-permission android:name="android.permission.INTERNET" />` oraz rejestracja `WeatherActivity`.
- **`data/WeatherData.kt`**: Model danych pogodowych (`WeatherData`) oraz reprezentacja stanu zapytania (`WeatherResult`).
- **`data/WeatherRepository.kt`**: Logika wykonywania zapytania `https://` za pomocą `HttpURLConnection` na `Dispatchers.IO` i parsowania `JSONObject`.
- **`MainActivity.kt`**: Pierwszy ekran aplikacji z polem `OutlinedTextField`, przyciskiem wyszukiwania, obsługą `rememberLauncherForActivityResult` oraz zapisem odczytem z `SharedPreferences`.
- **`WeatherActivity.kt`**: Drugi ekran pokazujący wskaźnik ładowania, prezentujący temperaturę i parametry pogodowe lub automatycznie powracający na ekran główny z informacją o błędzie.

---

## ⚙️ Weryfikacja i testy

Aplikację zweryfikowano pod kątem działania w emulatorze Android Studio:
1. **Poprawna nazwa miasta ("Warszawa")**: Dane są poprawnie pobierane z OpenWeather, temperatura i statystyki wyświetlają się w czytelnym interfejsie Compose.
2. **Spacja i polskie znaki ("Zielona Góra")**: Zapytanie działa bez zarzutu dzięki użyciu `URLEncoder.encode`.
3. **Błędna nazwa miasta**: Serwer zwraca kod 404, aplikacja bez awarii wraca do pierwszego ekranu i pokazuje czerwony komunikat pod polem tekstowym.
4. **Trwałość danych**: Po całkowitym zamknięciu aplikacji i ponownym uruchomieniu w polu czeka ostatnie poprawne miasto.
