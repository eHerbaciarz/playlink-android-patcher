# PlayLink Patcher

[English](#english) · [Polski](#polski)

<p align="center">
  <a href="docs/windows.webp"><img src="docs/windows.webp" width="70%" alt="PlayLink Patcher for Windows — APK folder selection"></a>
  <a href="docs/android.webp"><img src="docs/android.webp" width="22%" alt="PlayLink Patcher for Android — installed games and patch status"></a>
</p>

## English

**PlayLink Patcher helps you play PS4 PlayLink games again using a modern Android phone.** It repairs your own APK backups of PlayLink companion apps and some older Unity games. No game files are included.

### Why does this project exist?

A PS4 game can still work perfectly while the phone app you need to play it no longer opens. Even with an APK backup, Android may refuse to install the app, or the app may crash seconds after launch.

PlayLink Patcher checks each APK for known problems and applies the relevant fixes. These address installation restrictions on Android 15, changes to Android 16 system calls and memory allocation bugs in older Unity versions. **Compatibility with Android 17 has not yet been verified.**

### Downloads

| Platform | Download | What to open |
|---|---|---|
| Windows x64 | [Windows ZIP](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50867652906/artifacts/17467295834) | `PlayLinkPatcher.exe` |
| Android ARM64, Android 9+ | [Android ZIP · Alpha](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50874361509/artifacts/17470197150) | The APK inside the ZIP |
| Linux x86_64 | [Linux ZIP](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50867652906/artifacts/17466772068) | `PlayLinkPatcher-linux-x64.tar.gz` inside the ZIP |

Sign in to GitHub to download build artifacts. [GitHub Actions](https://github.com/eHerbaciarz/playlink-android-patcher/actions) downloads expire. If a link stops working, check for a newer build or follow the build instructions below. All three builds start in English. Select **Polski** on the first screen to switch languages.

> [!IMPORTANT]
> **Back up your data before uninstalling a game.** A patched APK has a different signature. If Android refuses to update the original app, you must uninstall it before installing the patched copy. Uninstalling deletes local app data. An APK backup does not include saves, settings or separate OBB files.

### Windows

1. Extract the entire ZIP. Open `PlayLinkPatcher.exe`. Keep the bundled `runtime` and `tools` folders next to it.
2. Paste a folder path or click **Browse…**, then **Scan folder**.
3. Review the fixes, select games and click **Patch selected**. The wizard leaves your originals untouched.
4. Click **Open folder** to find the patched copies and `patch.log` in a new `Patched-…` subfolder. Transfer the APKs to your phone.

### Android

1. Extract the ZIP and install `PlayLinkPatcher-0.4-arm64.apk`. Choose **English** or **Polski** at the top of the screen. Keep the existing installation if Android reports a signing conflict until you have exported previous results. Removing the patcher may erase its signing key. This experimental build runs offline without root or a computer.
2. Tap **Choose an APK file** to open a standalone APK, or tap a game under **Installed games** to copy it from your phone. For split installations, use the installed game so the patcher can collect all parts. The patcher cannot import a split set from `base.apk` alone or open XAPK or APKS archives.
3. Tap **Patch** and wait for signature verification. Use **Save original** and **Save patched APK** to export both versions. Save each part of a split package. The patcher keeps only the last successful set.
4. If the signatures differ, **Uninstall original game** appears. Back up your game data separately. When prompted, allow installs from this source, return and tap the button again. The patcher checks the original APKs against the installed files and verifies the patched signatures. If the copies differ, start again from the installed game.
5. Review the game name and package ID. Confirm removal only if you accept losing the local app data. Cancelling leaves the game in place.
6. Once Android removes the original, tap **Install patched version** and confirm installation in Android. If the signatures already match, go directly to this step.

Green tiles indicate **No patch needed** or **Patch detected**. Game titles follow the language selected in the patcher.

If an update fails, tap **Copy details** to copy the package name and installer message. A signing conflict requires a compatible signing key to update in place.

The installed games list checks for known patch markers in the background. **Patch detected** means a marker was found, not that every fix is present. **Status unknown** is inconclusive. Hidden Agenda and Erica display **No patch needed** based on their package names.

The signing key stays on your device. Removing the patcher or clearing its data may delete the key and prevent future in-place updates.

### Linux

Extract the ZIP, then unpack the tarball and launch the portable wizard from your desktop file manager. Alternatively, run these commands from the archive directory:

```sh
tar -xzf PlayLinkPatcher-linux-x64.tar.gz
cd playlink-patcher-linux
./playlink-patcher
```

Follow the same steps as on Windows. The separate terminal mode (`--cli`, also used without a graphical session) replaces files and keeps backups in `oryginalne_apk/`.

### Fixes and compatibility

- **Installation:** raises an outdated `targetSdkVersion` to 24. Check permissions manually after installation, especially on the Android build.
- **Startup:** redirects the three-argument `onServiceConnected` call to the two-argument version expected by Unity’s older JNI bridge.
- **Unity 2017–2018:** routes affected ARM64 memory allocations through `libmkal.so` to avoid crashes caused by widely scattered memory addresses.
- **Wordhunters 4.50.7:** restores 35 missing Polish strings.

### All PlayLink games

The table covers PS4 games and their Android companion apps. A listing does not imply patcher support. Tests refer to the indicated app versions, not every Android version or the Android Alpha build.

| Game | Package | Result |
|---|---|---|
| Knowledge is Power 1.5 | com.playstation.knowledge | ✅ Tested (Galaxy S24, Android 16) |
| Knowledge is Power: Decades 1.4 | com.playstation.kipdecades | ✅ Tested |
| That's You! 1.6 | com.playstation.iwyk | ✅ Tested |
| Frantics 1.8 | com.playstation.frantics | ✅ Tested |
| Chimparty 1.2 | com.napnokgames.chimparty | ✅ Tested |
| Melbits World 1.9 | com.melbot.melbitsworldplaylinkps4 | ✅ Tested |
| Wordhunters 4.50.7 | com.thumbfood.wordhunters | ✅ Tested · **Additional Polish language patch** (35 missing strings) |
| Just Deal With It! 1.2 | com.superpunkgames.justdealwithit | ✅ Tested |
| SingStar Celebration (SingStar Mic 3.9) | com.sony.singstar | ✅ Tested |
| Erica | com.flavourworks.ericapairing | ✅ Tested · No patch needed |
| Hidden Agenda | com.playstation.hiddenagenda | ✅ Tested · No patch needed |
| Planet of the Apes: Last Frontier | com.imaginati.potawar | ⚠️ **32-bit only.** The app cannot run on 64-bit-only phones. The patcher cannot convert it to ARM64. |
| UNO | com.ubisoft.unoplaylink | Not tested |
| Ticket to Ride: Classic Edition | com.daysofwonder.tt.androidPlayLink | Not tested |
| Battleship | com.ubisoft.battleship | Not tested |

Game list sources · [PlayStation Blog](https://blog.playstation.com/archive/2018/06/12/introducing-7-new-games-coming-soon-to-playlink-including-uno-chimparty-more/) · [PlayLink collection](https://playlink.vinking80s.com/complete-playlink-collection/)

### Build from source

For the portable desktop builds, use the [windows-wizard branch](https://github.com/eHerbaciarz/playlink-android-patcher/tree/windows-wizard), Linux, Go 1.24.7+ and JDK 21. Run `bash build.sh` to produce both archives in `dist/`.

For Android, switch to `android-patcher` and follow the [Android build instructions](https://github.com/eHerbaciarz/playlink-android-patcher/blob/android-patcher/android/README.md). Run `bash android/build.sh` from the repository root with JDK 17, Go, Gradle 8.10.2, Android SDK 35, NDK 27.2.12479018 and `ANDROID_HOME` configured.

### License and support

The patcher is free for personal use. Redistribution, modified versions and use of the code in other projects require the author's permission. See [LICENSE](LICENSE). The desktop packages include third-party components with their own [licenses](licenses). This independent project is unaffiliated with Sony Interactive Entertainment or the game developers. If you like the project, you can buy me a tea on [Suppi](https://suppi.pl/eherbaciarz) or [Ko-fi](https://ko-fi.com/eherbaciarz).

---

## Polski

**PlayLink Patcher pozwala znów grać w gry PlayLink na PS4 przy użyciu współczesnego telefonu z Androidem.** Naprawia Twoje kopie APK aplikacji towarzyszących PlayLink oraz niektórych starszych gier na silniku Unity. Projekt nie zawiera plików gier.

### Dlaczego powstał ten projekt?

Gra na PS4 może nadal działać bez zarzutu, ale bez aplikacji na telefonie nie da się dołączyć do rozgrywki. Nawet jeśli masz kopię APK, Android może zablokować instalację, a starsza aplikacja potrafi zamknąć się kilka sekund po uruchomieniu.

PlayLink Patcher sprawdza każdy plik APK i dobiera poprawki do wykrytych problemów. Usuwa przeszkody w instalacji na Androidzie 15, dostosowuje aplikacje do zmian w Androidzie 16 i naprawia błędy zarządzania pamięcią w starszych wersjach Unity. **Zgodność z Androidem 17 nie została jeszcze potwierdzona.**

### Pobieranie

| Platforma | Pobierz | Co otworzyć |
|---|---|---|
| Windows x64 | [ZIP dla Windows](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50867652906/artifacts/17467295834) | `PlayLinkPatcher.exe` |
| Android ARM64 od wersji 9 | [ZIP dla Androida · Alpha](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50874361509/artifacts/17470197150) | Plik APK z archiwum |
| Linux x86_64 | [ZIP dla Linuksa](https://github.com/eHerbaciarz/playlink-android-patcher/actions/runs/50867652906/artifacts/17466772068) | `PlayLinkPatcher-linux-x64.tar.gz` z archiwum ZIP |

Wszystkie trzy wersje domyślnie uruchamiają się po angielsku. Na pierwszym ekranie wybierz **Polski**, aby zmienić język.

Aby pobrać paczki z GitHub Actions, zaloguj się na GitHubie. Paczki z [GitHub Actions](https://github.com/eHerbaciarz/playlink-android-patcher/actions) z czasem wygasają. Jeśli link przestanie działać, poszukaj nowszej kompilacji lub skorzystaj z instrukcji budowania poniżej.

> [!IMPORTANT]
> **Przed odinstalowaniem gry zabezpiecz jej dane.** Poprawiony APK ma inny podpis. Jeśli Android odrzuci aktualizację, przed instalacją poprawionej wersji trzeba odinstalować oryginał. Usunięcie aplikacji kasuje jej lokalne dane. Kopia APK nie zawiera zapisów gry, ustawień ani osobnych plików OBB.

### Windows

1. Rozpakuj cały ZIP. Uruchom `PlayLinkPatcher.exe`. Zostaw obok niego foldery `runtime` i `tools`.
2. Wybierz **Polski**. Wklej ścieżkę lub kliknij **Przeglądaj…**, a następnie **Skanuj folder**.
3. Sprawdź listę poprawek, zaznacz gry i wybierz **Zastosuj poprawki**. Kreator pozostawi oryginały bez zmian.
4. Kliknij **Otwórz folder**. W nowym podfolderze `Patched-…` znajdziesz kopie APK i dziennik `patch.log`. Skopiuj poprawione pliki na telefon.

### Android

1. Rozpakuj ZIP i zainstaluj `PlayLinkPatcher-0.4-arm64.apk`. Wybierz **English** lub **Polski** u góry ekranu. Jeśli Android zgłosi konflikt podpisów, przed usunięciem poprzedniej wersji wyeksportuj wyniki. Odinstalowanie patchera może usunąć klucz podpisujący. Wersja testowa działa offline, bez roota i bez komputera.
2. Naciśnij **Wybierz plik APK** lub wybierz grę z listy **Zainstalowane gry**. Jeśli aplikacja składa się z kilku plików APK, wybierz ją z listy, aby patcher pobrał wszystkie części. Program nie obsługuje samego `base.apk` z takiego zestawu ani archiwów XAPK i APKS.
3. Naciśnij **Popraw** i poczekaj na weryfikację podpisu. Wybierz **Zapisz oryginał** oraz **Zapisz poprawkę**. W przypadku zestawu APK zapisz każdą część osobno. Patcher przechowuje tylko ostatni poprawnie przetworzony zestaw.
4. Jeśli podpisy się różnią, pojawi się przycisk **Odinstaluj oryginalną grę**. Osobno zabezpiecz dane gry. Jeśli Android poprosi o zgodę na instalację z tego źródła, nadaj ją, wróć i ponownie naciśnij przycisk. Patcher porówna kopie APK z zainstalowanymi plikami oraz sprawdzi podpisy poprawionych plików. Jeśli kopie się różnią, zacznij ponownie od wyboru zainstalowanej gry.
5. Sprawdź nazwę gry i identyfikator pakietu. Potwierdź odinstalowanie tylko wtedy, gdy zgadzasz się na usunięcie lokalnych danych gry. Po anulowaniu gra pozostanie na telefonie.
6. Po usunięciu oryginału wybierz **Zainstaluj poprawioną wersję** i potwierdź instalację w Androidzie. Jeśli podpisy są zgodne, przejdź od razu do tego kroku.

Zielone kafelki oznaczają **Nie wymaga poprawki** lub **Wykryto poprawkę**. Nazwy gier zależą od języka wybranego w patcherze.

Gdy aktualizacja się nie powiedzie, wybierz **Kopiuj szczegóły**, aby skopiować nazwę pakietu i komunikat instalatora. Aktualizacja bez usuwania aplikacji wymaga zgodnego podpisu.

Na liście zainstalowanych gier patcher sprawdza w tle oznaczenia poprawek. **Wykryto poprawkę** oznacza wykrycie co najmniej jednego znacznika, bez gwarancji kompletności poprawek. **Nie ustalono statusu** oznacza brak jednoznacznego wyniku. Ukryty Plan i Erica mają status **Nie wymaga poprawki** na podstawie identyfikatora pakietu.

Klucz do podpisywania APK pozostaje na telefonie. Odinstalowanie patchera lub wyczyszczenie jego danych może usunąć klucz i uniemożliwić kolejne aktualizacje bez odinstalowania gry.

### Linux

Rozpakuj ZIP, a następnie archiwum tar.gz. Uruchom kreator w menedżerze plików lub wpisz w terminalu w katalogu z archiwum:

```sh
tar -xzf PlayLinkPatcher-linux-x64.tar.gz
cd playlink-patcher-linux
./playlink-patcher
```

Dalej postępuj jak w Windows. Osobny tryb terminalowy (`--cli`, także przy braku środowiska graficznego) zastępuje pliki i zachowuje kopie w `oryginalne_apk/`.

### Co naprawia patcher?

| Problem | Objaw | Poprawka |
|---|---|---|
| Android 16 wywołuje nową metodę `ServiceConnection.onServiceConnected(ComponentName, IBinder, IBinderSession)`; stary most Java↔C# Unity (`bitter.jnibridge.JNIBridge`) przekazuje ją do C#, który jej nie zna | `NoSuchMethodError` ok. 2 s po starcie | wywołanie 3-argumentowe jest przekierowane na wersję 2-argumentową (smali) |
| Alokator Unity 2017–2018 (`UnityDefaultAllocator`) śledzi bloki w tablicy obsługującej adresy tylko z 5 okien po 4 GB; Scudo w nowych Androidach rozrzuca pamięć szerzej | `Using memoryadresses from more that 16GB of memory`, potem SIGSEGV | importy `malloc/free/calloc/realloc/memalign` z `libunity.so` są przepięte na `libmkal.so`, który obsługuje je z jednego ciągłego obszaru (dlmalloc mspace) |
| `targetSdkVersion < 24` | Android 15+ blokuje instalację | targetSdk → 24 (po instalacji sprawdź uprawnienia) |
| Wordhunters 4.50.7: 35 pustych tekstów po polsku | na ekranie klucze typu `ID_MENU_SINGLE_PLAYER` | uzupełnione polskie tłumaczenia (`translations/wordhunters_pl.json`) |

Wersja komputerowa ustawia w manifeście `allowNativeHeapPointerTagging="false"` i `extractNativeLibs="true"`. Wersja na Androida zmienia te flagi tylko wtedy, gdy już istnieją.

### Wszystkie gry PlayLink

Tabela obejmuje gry na PS4 i ich aplikacje na Androida. Nie wszystkie aplikacje obsługuje patcher. Wyniki dotyczą wskazanych wersji aplikacji, nie każdej wersji Androida ani mobilnego patchera w fazie alfa.

| Gra | Pakiet | Wynik |
|---|---|---|
| Wiedza to potęga 1.5 | com.playstation.knowledge | ✅ Przetestowano (Galaxy S24, Android 16) |
| Wiedza to potęga: Dekady 1.4 | com.playstation.kipdecades | ✅ Przetestowano |
| That's You! 1.6 | com.playstation.iwyk | ✅ Przetestowano |
| Frantics 1.8 | com.playstation.frantics | ✅ Przetestowano |
| Chimparty 1.2 | com.napnokgames.chimparty | ✅ Przetestowano |
| Melbits World 1.9 | com.melbot.melbitsworldplaylinkps4 | ✅ Przetestowano |
| Wordhunters 4.50.7 | com.thumbfood.wordhunters | ✅ Przetestowano · **Dodatkowa łatka PL** (35 brakujących tekstów) |
| Just Deal With It! 1.2 | com.superpunkgames.justdealwithit | ✅ Przetestowano |
| SingStar Celebration (SingStar Mic 3.9) | com.sony.singstar | ✅ Przetestowano |
| Erica | com.flavourworks.ericapairing | ✅ Przetestowano · Nie wymaga poprawek |
| Hidden Agenda | com.playstation.hiddenagenda | ✅ Przetestowano · Nie wymaga poprawek |
| Planet of the Apes: Last Frontier | com.imaginati.potawar | ⚠️ **Tylko 32 bity.** Aplikacja nie działa na telefonach obsługujących wyłącznie aplikacje 64-bitowe. Patcher nie konwertuje jej do ARM64. |
| UNO | com.ubisoft.unoplaylink | Nie przetestowano |
| Ticket to Ride: Classic Edition | com.daysofwonder.tt.androidPlayLink | Nie przetestowano |
| Battleship | com.ubisoft.battleship | Nie przetestowano |

Źródła listy gier · [PlayStation Blog](https://blog.playstation.com/archive/2018/06/12/introducing-7-new-games-coming-soon-to-playlink-including-uno-chimparty-more/) · [PlayLink collection](https://playlink.vinking80s.com/complete-playlink-collection/)

### Budowanie ze źródeł

Wersje przenośne znajdziesz na [gałęzi windows-wizard](https://github.com/eHerbaciarz/playlink-android-patcher/tree/windows-wizard). Pod Linuksem z Go 1.24.7+ i JDK 21 uruchom `bash build.sh`. Oba archiwa znajdziesz w `dist/`.

Dla Androida przejdź na gałąź `android-patcher` i skorzystaj z [instrukcji budowania](https://github.com/eHerbaciarz/playlink-android-patcher/blob/android-patcher/android/README.md). Ustaw `ANDROID_HOME` i uruchom `bash android/build.sh` w katalogu głównym repozytorium. Potrzebujesz JDK 17, Go, Gradle 8.10.2, Android SDK 35 i NDK 27.2.12479018.

### Wsparcie

Projekt jest i zawsze będzie darmowy. Jeśli chcesz postawić mi herbatę 🍵
This project is and will always be free. If you'd like to buy me a tea:

[![Suppi](https://img.shields.io/badge/Suppi-eHerbaciarz-6454EA)](https://suppi.pl/eherbaciarz)  [![Ko-fi](https://img.shields.io/badge/Ko--fi-Herbaciarz-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/eherbaciarz)

### Licencje

- Kod tego projektu: darmowy do własnego użytku. Rozpowszechnianie, przeróbki i użycie w innych projektach tylko za zgodą autora ([LICENSE](LICENSE)).
- `native/mkalloc/dlmalloc.c`: dlmalloc 2.8.6, Doug Lea — domena publiczna (CC0).
- Paczka binarna zawiera też: Eclipse Temurin JRE (GPLv2 + Classpath Exception),
  Apktool (Apache 2.0), uber-apk-signer (Apache 2.0). Licencje są w folderze `licenses\`.

Projekt nie jest powiązany z Sony Interactive Entertainment ani twórcami gier.
Nazwy gier służą wyłącznie do opisania, czego dotyczą poprawki.
