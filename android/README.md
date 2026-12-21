# PlayLink Patcher na Androida • wersja testowa

Telefon ARM64, Android 9 lub nowszy. Aplikacja działa lokalnie i nie wymaga roota.
Lista 12 rozpoznawanych pakietów jest w src/main/AndroidManifest.xml. Rozpoznanie nazwy nie gwarantuje zgodności wersji gry.

## Użycie

1. Wybierz uniwersalny APK lub dotknij zainstalowanej gry. Dla instalacji dzielonej aplikacja kopiuje także dostępne części split APK.
2. Poczekaj na weryfikację podpisu. Przed kolejnym zadaniem zapisz oryginał oraz wynik. Przy wielu APK wyeksportuj każdą część. W pamięci patchera zostaje tylko ostatni udany zestaw.
3. Instalację potwierdź w systemie. Po nadaniu uprawnienia do instalacji wróć do patchera i ponownie wybierz instalację. Przy innym podpisie Android zablokuje aktualizację.
4. Odinstalowanie gry usuwa jej prywatne dane. Kopia APK nie zawiera zapisów, pobranych zasobów OBB ani ustawień. Przetestuj wynik na osobnym urządzeniu przed usunięciem oryginału.
5. Po zmianie target SDK sprawdź ręcznie potrzebne uprawnienia gry, np. mikrofon.

Klucz do podpisywania gier jest generowany lokalnie w Android Keystore. Odinstalowanie patchera lub usunięcie jego danych może spowodować utratę klucza. Zachowaj też własny stały klucz do podpisywania samego patchera, jeśli budujesz kolejne wersje. APK debug z różnych maszyn CI mogą mieć różne podpisy.

## Zakres

- Przekierowanie wywołania onServiceConnected przez JNIBridge, poprawka alokatora Unity ARM64 i uzupełnienie PL dla zgodnego pliku Wordhunters.
- Zmiana istniejącego liczbowego targetSdkVersion poniżej 24 na 24 i istniejących flag extractNativeLibs oraz allowNativeHeapPointerTagging. Brakujące flagi nie są dopisywane.
- Import pojedynczego APK z dysku. Bez obsługi archiwów XAPK/APKS i bez scalania splitów. Nie wybieraj samego base.apk z zestawu.
- Weryfikacja podpisu APK v2 nie testuje uruchamiania gry ani jej połączenia z konsolą.

## Budowanie

W Linuksie z JDK 17, Go zgodnym z go.mod, Gradle 8.10.2, Android SDK 35 i NDK 27.2.12479018 ustaw ANDROID_HOME i wykonaj z katalogu repozytorium:

```sh
bash android/build.sh
```

Wynik znajdziesz w android/build/outputs/apk/debug/. Workflow Android patcher publikuje artefakt PlayLink-Android-arm64.
