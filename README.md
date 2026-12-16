# Programowanie Systemów Mobilnych - Konspekt 7: Protokół HTTP - część I

Sprawozdanie z wykonania laboratorium dotyczącego pobierania danych pogodowych z serwisu **OpenWeather** z wykorzystaniem protokołu **HTTP (HTTPS)**, języka **Kotlin** oraz interfejsu **Jetpack Compose**.

---

## Cel i zakres projektu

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

## Zrzuty ekranu aplikacji

| 1. Ekran wprowadzania miasta | 2. Ekran ładowania danych |
| :---: | :---: |
| ![Ekran wprowadzania](screenshots/input_screen.png) | ![Ekran ładowania](screenshots/loading_screen.png) |

| 3. Wyświetlenie wyników pogody | 4. Obsługa błędu (np. nieistniejące miasto 404) |
| :---: | :---: |
| ![Ekran pogody](screenshots/weather_screen.png) | ![Ekran błędu](screenshots/error_screen.png) |

---

## Struktura i architektura kodu

Project składa się z następujących kluczowych plików:

- **`local.properties`**: Przechowywanie klucza `OPENWEATHER_API_KEY=tu_wpisac_klucz` (plik jest wykluczony w `.gitignore`, co chroni klucz przed trafieniem do repozytorium).
- **`app/build.gradle.kts`**: Konfiguracja włączenia `buildConfig = true` i odczytu klucza z `local.properties`.
- **`AndroidManifest.xml`**: Wpis uprawnienia `<uses-permission android:name="android.permission.INTERNET" />` oraz rejestracja `WeatherActivity`.
- **`data/WeatherData.kt`**: Model danych pogodowych (`WeatherData`) oraz reprezentacja stanu zapytania (`WeatherResult`).
- **`data/WeatherRepository.kt`**: Logika wykonywania zapytania `https://` za pomocą `HttpURLConnection` na `Dispatchers.IO` i parsowania `JSONObject`.
- **`MainActivity.kt`**: Pierwszy ekran aplikacji z polem `OutlinedTextField`, przyciskiem wyszukiwania, obsługą `rememberLauncherForActivityResult` oraz zapisem odczytem z `SharedPreferences`.
- **`WeatherActivity.kt`**: Drugi ekran pokazujący wskaźnik ładowania, prezentujący temperaturę i parametry pogodowe lub automatycznie powracający na ekran główny z informacją o błędzie.

---

## Weryfikacja i testy

Aplikację zweryfikowano pod kątem działania w emulatorze Android Studio:
1. **Poprawna nazwa miasta ("Warszawa")**: Dane są poprawnie pobierane z OpenWeather, temperatura i statystyki wyświetlają się w czytelnym interfejsie Compose.
2. **Spacja i polskie znaki ("Zielona Góra")**: Zapytanie działa bez zarzutu dzięki użyciu `URLEncoder.encode`.
3. **Błędna nazwa miasta**: Serwer zwraca kod 404, aplikacja bez awarii wraca do pierwszego ekranu i pokazuje czerwony komunikat pod polem tekstowym.
4. **Trwałość danych**: Po całkowitym zamknięciu aplikacji i ponownym uruchomieniu w polu czeka ostatnie poprawne miasto.

---

# Programowanie Systemów Mobilnych - Konspekt 8: Protokół HTTP - część II

Sprawozdanie z rozbudowy aplikacji pogodowej z Konspektu 7 o deklaratywną komunikację HTTP (**Retrofit** + **kotlinx.serialization**), zarządzanie stanem w **ViewModel**, ręczne i automatyczne odświeżanie danych, pobieranie ikon pogodowych (**Coil 3**), reagowanie na brak dostępu do internetu oraz lokalne testy jednostkowe rozbioru odpowiedzi.

---

## Cel i zakres rozbudowy

Celem rozbudowy było przeniesienie warstwy sieciowej i zarządzania stanem ekranu na rozwiązania deklaratywne oraz odporne na obrót ekranu, utratę sieci i zmiany cyklu życia aplikacji.

### Główne wymagania projektu:
1. **Zadanie 1. Zapytanie napisane deklaracją (`Retrofit` + `kotlinx.serialization`)**:
   - Zastąpienie ręcznego `HttpURLConnection`, `URLEncoder` i `JSONObject` interfejsem `WeatherApiService` z adnotacjami `@GET("weather")` i `@Query` oraz adresem bazowym zakończonym ukośnikiem (`https://api.openweathermap.org/data/2.5/`).
   - Opisanie potrzebnych pól odpowiedzi klasami danych `@Serializable` (`WeatherResponse`, `WeatherConditionDto`, `MainWeatherDto`, `WindDto`) z mapowaniem `@SerialName("feels_like")` oraz flagą `ignoreUnknownKeys = true`.
   - Rozróżnianie błędów serwera (`HttpException` dla kodów `404` i `401`), braku połączenia (`IOException`) oraz błędów deserializacji (`SerializationException`) z zachowaniem poprawnego propagowania `CancellationException`.

2. **Zadanie 2. Jedno miejsce na stan ekranu (`WeatherViewModel`)**:
   - Przeniesienie całego stanu drugiego ekranu do pojedynczego obiektu `WeatherUiState` udostępnianego przez `StateFlow` z klasy `WeatherViewModel` (`AndroidViewModel` bez żadnych referencji do `Activity` lub elementów UI).
   - Odbieranie stanu w Compose funkcją `collectAsStateWithLifecycle()`.
   - Pobieranie danych uruchamiane w `viewModelScope`, dzięki czemu obrót urządzenia nie niszczy stanu ani nie ponawia zapytania sieciowego.

3. **Zadanie 3. Odświeżanie ręczne i automatyczne**:
   - Obsługa gestu pociągnięcia w dół przy użyciu `PullToRefreshBox` i `rememberPullToRefreshState()` (z kontenerem `verticalScroll` zapewniającym działanie gestu).
   - Gwarantowane zdejmowanie wskaźnika odświeżania (`isRefreshing = false`) w bloku `finally` zarówno przy sukcesie, jak i błędzie.
   - Zachowanie dotychczasowych danych na ekranie podczas odświeżania oraz w razie błędu (wyświetlenie komunikatu bez czyszczenia widoku).
   - Automatyczne odświeżanie co **5 minut** w korutynie w `viewModelScope` z pauzowaniem odliczania po przejściu aplikacji w tło (`ON_STOP` z pominięciem `isChangingConfigurations`) i wznawianiem po powrocie (`ON_START`).

4. **Zadanie 4. Ikona warunków pogodowych (`Coil 3`)**:
   - Odczyt pola `icon` z tablicy `weather` i budowanie adresu `https://openweathermap.org/img/wn/{icon}@2x.png`.
   - Wyświetlenie ikony obok temperatury przy użyciu `AsyncImage` (`coil-compose` + `coil-network-okhttp`) ze stałym rozmiarem `72.dp` zapobiegającym przeskakiwaniu układu.
   - Ustawienie opisu dla czytnika ekranu (`contentDescription = formattedDescription`) oraz własnych grafik wektorowych dla stanów ładowania (`ic_weather_placeholder`) i błędu/braku ikony (`ic_weather_error`).

5. **Zadanie 5. Zachowanie bez dostępu do sieci**:
   - Dodanie uprawnienia `android.permission.ACCESS_NETWORK_STATE` w `AndroidManifest.xml`.
   - Monitorowanie sieci domyślnej za pomocą `ConnectivityManager.registerDefaultNetworkCallback` w `callbackFlow` (`NetworkMonitor`) z weryfikacją obu cech: `NET_CAPABILITY_INTERNET` oraz `NET_CAPABILITY_VALIDATED` (odróżnienie samego połączenia np. z hotelowym Wi-Fi od realnego dostępu do internetu) i wyrejestrowaniem callbacka w `awaitClose`.
   - Na pierwszym ekranie (`MainScreen`): widoczny u góry pasek `OfflineBanner` i zablokowany przycisk wyszukiwania w trybie offline.
   - Na drugim ekranie (`WeatherScreen`): pasek `OfflineBanner`, blokada odświeżania gestem i co 5 minut, zachowanie pobranych danych wraz z informacją o wieku danych (`Zaktualizowano o HH:mm (dane sprzed X minut)`) oraz samoczynne odświeżenie i ukrycie paska po odzyskaniu połączenia.

6. **Zadanie 6. Test rozbioru odpowiedzi**:
   - Zapisanie przykładowej pełnej odpowiedzi OpenWeatherMap w `app/src/test/resources/weather_response.json`.
   - Dodanie lokalnych testów jednostkowych JUnit (`WeatherResponseParsingTest`) sprawdzających poprawność deserializacji wszystkich pól przy użyciu produkcyjnej konfiguracji `WeatherNetwork.json` oraz odporność na dodatkowe, nieznane pola dzięki `ignoreUnknownKeys = true`.

---

## Porównanie ilości kodu (Konspekt 7 vs Konspekt 8)

Poniżej zestawiono rozmiar kodu odpowiadającego za wykonanie zapytania HTTP i rozbiór odpowiedzi JSON między wersją ręczną (Konspekt 7) a deklaratywną (Konspekt 8):

| Element / plik | Konspekt 7 (`HttpURLConnection` + `JSONObject`) | Konspekt 8 (`Retrofit` + `kotlinx.serialization`) |
| :--- | :---: | :---: |
| **`WeatherRepository.kt`** | **82 linie** (73 niepuste) — ręczny URL, `HttpURLConnection`, obsługa strumienia, kodów HTTP i parsowania `JSONObject` | **39 linii** (35 niepustych) — wywołanie zawieszającej metody API i obsługa wyjątków (`HttpException`, `IOException`, `SerializationException`) |
| **`WeatherApiService.kt`** | — *(brak)* | **34 linie** (29 niepustych) — deklaratywny interfejs `@GET` / `@Query` i konfiguracja `Retrofit` + `Json` |
| **`WeatherResponse.kt`** | — *(brak, ręczne `getDouble`/`getInt` w repozytorium)* | **46 linii** (40 niepustych, w tym 25 niepustych dla samych klas DTO `@Serializable`) |
| **Kod samego zapytania i parsowania** | ~47 niepustych linii kodu imperatywnego | Deklaracja interfejsu + schematu DTO; brak ręcznego łączenia URL, otwierania gniazd, odczytu strumienia i wyciągania kluczy z `JSONObject` |

**Wniosek:** Samego kodu repozytorium ubyło o **52%** (z 82 do 39 linii), a pozostała część kodu w `WeatherApiService.kt` i `WeatherResponse.kt` jest w pełni deklaratywna (opisuje kontrakt API i kształt danych zamiast kroków technicznych komunikacji HTTP), co eliminuje powtarzalny kod sieciowy i pozwala testować parser bez dostępu do sieci.

---

## Struktura i architektura kodu (Konspekt 8)

Najważniejsze zmiany oraz nowe pliki dodane w ramach rozbudowy:

- **`gradle/libs.versions.toml`**, **`build.gradle.kts`**, **`app/build.gradle.kts`**: Dodanie wtyczki `kotlin-serialization` oraz bibliotek `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`, `retrofit` (`3.0.0`), `converter-kotlinx-serialization` (`3.0.0`), `kotlinx-serialization-json` (`1.9.0`), `coil-compose` (`3.6.3`) i `coil-network-okhttp` (`3.6.3`); aktualizacja wersji Kotlina do `2.4.10` w `libs.versions.toml` dla zgodności metadanych z `coil3:3.6.3`.
- **`app/src/main/AndroidManifest.xml`**: Dodanie uprawnienia `<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />`.
- **`data/WeatherData.kt`**: Rozszerzenie modelu `WeatherData` o pole `iconCode` oraz właściwość `iconUrl`.
- **`data/WeatherResponse.kt`**: Klasy DTO z adnotacjami `@Serializable` i `@SerialName("feels_like")` oraz funkcja mapująca `toWeatherData()`.
- **`data/WeatherApiService.kt`**: Interfejs `WeatherApiService` oraz obiekt `WeatherNetwork` udostępniający instancję `Json` (`ignoreUnknownKeys = true`) i klienta Retrofit.
- **`data/WeatherRepository.kt`**: Przepisanie pobierania pogody na wywołanie `WeatherNetwork.api.getCurrentWeather(...)`.
- **`data/NetworkMonitor.kt`**: Obserwacja zmian sieci domyślnej w oparciu o `ConnectivityManager`, `NetworkCapabilities.NET_CAPABILITY_VALIDATED` i `callbackFlow`.
- **`ui/WeatherViewModel.kt`**: Stan ekranu `WeatherUiState` w `StateFlow`, obsługa pobierania początkowego, odświeżania ręcznego (`refresh()`), samoczynnego odświeżania po powrocie sieci oraz 5-minutowego cyklu odświeżania wstrzymywanego w tle.
- **`ui/OfflineBanner.kt`** oraz **`res/drawable/ic_weather_placeholder.xml`**, **`res/drawable/ic_weather_error.xml`**: Baner braku połączenia oraz wektorowe zastępniki dla ładowanej z sieci ikony pogody.
- **`MainActivity.kt`**, **`WeatherActivity.kt`**: Podpięcie obserwacji stanu sieci na obu ekranach oraz integracja `WeatherScreen` z `WeatherViewModel`, `PullToRefreshBox`, cyklem życia (`ON_START` / `ON_STOP`) i `AsyncImage`.
- **`app/src/test/resources/weather_response.json`** oraz **`app/src/test/java/com/example/lab7/WeatherResponseParsingTest.kt`**: Zasób testowy i lokalne testy jednostkowe parsowania JSON.

---

## Weryfikacja i testy

Po zakończeniu implementacji zweryfikowano projekt automatycznie w środowisku lokalnym (bez konieczności uruchamiania emulatora):
1. **Testy jednostkowe (`:app:testDebugUnitTest --rerun-tasks`)**: Zakończone powodzeniem (**3 passed, 0 skipped, 0 failed**), w tym oba testy z `WeatherResponseParsingTest` weryfikujące rozbiór zapisanej odpowiedzi z `/weather_response.json` oraz ignorowanie nieznanych pól bez sieci.
2. **Kompilacja aplikacji (`:app:assembleDebug`)**: Zakończona sukcesem (`BUILD SUCCESSFUL`).
3. **Realizacja założeń konspektu**:
   - Komunikacja HTTP i deserializacja oparte w pełni o `Retrofit` i `kotlinx.serialization`.
   - Stan ekranu pogodowego i logika odświeżania przeniesione do `WeatherViewModel` ze stanem obserwowanym przez `collectAsStateWithLifecycle()`.
   - Odświeżanie gestem (`PullToRefreshBox`), zdejmowanie wskaźnika na ścieżce błędu, zachowanie poprzednich danych, pętla 5-minutowa wstrzymywana w tle, ikona pogody w `AsyncImage` oraz reakcja obu ekranów na utratę i powrót zweryfikowanego dostępu do internetu.
