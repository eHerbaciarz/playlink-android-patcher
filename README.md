# PlayLink Patcher

**[PL]** Narzędzie, które poprawia stare gry PlayLink (i podobne gry na Unity) na Androida tak,
żeby instalowały się i działały na Androidzie 15/16. Repozytorium **nie zawiera żadnych gier** —
każdy łata własne pliki APK.

**[EN]** A tool that patches old Sony PlayLink Android companion apps (and similar Unity games) so they
install and run on Android 15/16. This repository **contains no game files** — you patch your own APKs.

---

## Jak używać (Windows)

1. Pobierz paczkę `PlayLinkPatcher-win64.zip` z zakładki Releases i rozpakuj ją w całości
   (exe potrzebuje folderów `runtime\` i `tools\` obok siebie).
2. Wrzuć pliki APK gier do jednego folderu.
3. Uruchom `PlayLinkPatcher.exe` i wskaż folder (albo przeciągnij folder na exe).
4. Program pokaże listę gier i co w każdej poprawi. Po potwierdzeniu poprawione pliki
   zastąpią oryginały, a oryginały trafią do podfolderu `oryginalne_apk`.
5. Na telefonie odinstaluj oryginalną wersję gry (inny podpis) i zainstaluj poprawioną.
   Play Protect może ostrzec o „starszej wersji Androida” — wybierz *Zainstaluj mimo to*.

Nie trzeba instalować Pythona ani Javy — przenośna Java jest w paczce.

## Jak używać (Linux x86_64)

```sh
tar xzf PlayLinkPatcher-linux-x64.tar.gz
cd playlink-patcher-linux
./playlink-patcher ~/Pobrane/playlink     # albo bez argumentu: okno wyboru (zenity/kdialog) lub pytanie o ścieżkę
```

Dalej tak samo jak na Windows: lista gier, potwierdzenie `T`, oryginały w `oryginalne_apk/`.

## Co jest poprawiane

| Problem | Objaw | Poprawka |
|---|---|---|
| Android 16 wywołuje nową metodę `ServiceConnection.onServiceConnected(ComponentName, IBinder, IBinderSession)`; stary most Java↔C# Unity (`bitter.jnibridge.JNIBridge`) przekazuje ją do C#, który jej nie zna | `NoSuchMethodError` ok. 2 s po starcie | wywołanie 3-argumentowe jest przekierowane na wersję 2-argumentową (smali) |
| Alokator Unity 2017–2018 (`UnityDefaultAllocator`) śledzi bloki w tablicy obsługującej adresy tylko z 5 okien po 4 GB; Scudo w nowych Androidach rozrzuca pamięć szerzej | `Using memoryadresses from more that 16GB of memory`, potem SIGSEGV | importy `malloc/free/calloc/realloc/memalign` z `libunity.so` są przepięte na `libmkal.so`, który obsługuje je z jednego ciągłego obszaru (dlmalloc mspace) |
| `targetSdkVersion < 24` | Android 15+ blokuje instalację | targetSdk → 24 + prośba o uprawnienia przy starcie |
| Wordhunters 4.50.7: 35 pustych tekstów po polsku | na ekranie klucze typu `ID_MENU_SINGLE_PLAYER` | uzupełnione polskie tłumaczenia (`translations/wordhunters_pl.json`) |

Dodatkowo w manifeście: `allowNativeHeapPointerTagging="false"`, `extractNativeLibs="true"`.

Gry z samymi bibliotekami 32-bit (np. *Planet of the Apes: Last Frontier*, Unity 5.6) nie dadzą
się uruchomić na telefonach bez obsługi 32-bit — tego nie da się naprawić łatką.

## Przetestowane

| Gra | Pakiet | Wynik |
|---|---|---|
| Wiedza to potęga 1.5 | com.playstation.knowledge | działa (Galaxy S24, Android 16) |
| Wiedza to potęga: Dekady 1.4 | com.playstation.kipdecades | uruchamia się |
| That's You! 1.6 | com.playstation.iwyk | uruchamia się |
| Frantics 1.8 | com.playstation.frantics | uruchamia się |
| Chimparty 1.2 | com.napnokgames.chimparty | do sprawdzenia |
| Melbits World 1.9 | com.melbot.melbitsworldplaylinkps4 | do sprawdzenia |
| Wordhunters 4.50.7 | com.thumbfood.wordhunters | do sprawdzenia |
| Just Deal With It! 1.2 | com.superpunkgames.justdealwithit | do sprawdzenia |
| SingStar Mic 3.9 | com.sony.singstar | do sprawdzenia |
| Erica, Hidden Agenda | — | nie wymagają poprawek |

## Budowanie ze źródeł

Gotowe paczki buduje GitHub Actions: wystarczy wypchnąć tag, np. `git tag v1.0 && git push --tags`, a w zakładce Releases pojawi się szkic wydania z oboma archiwami.

Wymagania: Go 1.24+, a do przebudowy `libmkal.so` także clang + lld.

```sh
./build.sh          # buduje dist/PlayLinkPatcher-win64.zip i dist/PlayLinkPatcher-linux-x64.tar.gz
./native/mkalloc/build.sh   # opcjonalnie: przebudowa assets/libmkal.so
```

## Wsparcie / Support

Projekt jest i zawsze będzie darmowy. Jeśli chcesz postawić mi herbatę 🍵
This project is and will always be free. If you'd like to buy me a tea:

[![Ko-fi](https://img.shields.io/badge/Ko--fi-Herbaciarz-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/eherbaciarz)

## Licencje

- Kod tego projektu: darmowy do własnego użytku. Rozpowszechnianie, przeróbki i użycie w innych projektach tylko za zgodą autora ([LICENSE](LICENSE)).
- `native/mkalloc/dlmalloc.c`: dlmalloc 2.8.6, Doug Lea — domena publiczna (CC0).
- Paczka binarna zawiera też: Eclipse Temurin JRE (GPLv2 + Classpath Exception),
  Apktool (Apache 2.0), uber-apk-signer (Apache 2.0). Licencje są w folderze `licenses\`.

Projekt nie jest powiązany z Sony Interactive Entertainment ani twórcami gier.
Nazwy gier służą wyłącznie do opisania, czego dotyczą poprawki.
