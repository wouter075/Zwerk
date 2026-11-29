# Zwerk

Een open-source buienradar voor Android. Geen advertenties, geen tracking, geen Google Play Services.

- **Radarkaart** van Nederland met de buien van het afgelopen uur en de verwachting voor de komende 2 uur, als animatie.
- **Neerslaggrafiek** voor jouw locatie: hoeveel mm/u er de komende 2 uur valt, per 5 minuten.
- **Verwachting per dag** voor 10 dagen. Tik op een dag voor het verloop per uur (temperatuur, neerslag, wind).

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_radar.png" width="200" alt="Radarkaart met neerslaggrafiek">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_verwachting_radar.png" width="200" alt="Neerslagverwachting over een uur">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_dagen.png" width="200" alt="Verwachting per dag">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_dagverloop.png" width="200" alt="Verloop per uur">
</p>

## Databronnen

| Wat | Bron | Licentie |
| --- | --- | --- |
| Radar (afgelopen uur) | [KNMI – `nl_rdr_data_rtcor_5m`](https://dataplatform.knmi.nl/dataset/nl-rdr-data-rtcor-5m-1-0) | CC-BY 4.0 |
| Neerslagverwachting 0–2 uur | [KNMI – `radar_forecast`](https://dataplatform.knmi.nl/dataset/radar-forecast-2-0) | CC-BY 4.0 |
| Dag- en uurverwachting | [Open-Meteo](https://open-meteo.com), model KNMI HARMONIE (`knmi_seamless`) | CC-BY 4.0 |
| Kaart | [OpenFreeMap](https://openfreemap.org), © OpenStreetMap-bijdragers | ODbL |

## KNMI API-key

Radarbeelden komen rechtstreeks van de KNMI Open Data API. Daarvoor heeft elke gebruiker een **eigen, gratis key** nodig:

1. Vraag een key aan op <https://developer.dataplatform.knmi.nl/register/>.
2. Vul hem in de app in bij **Instellingen → KNMI API-key**.

De key blijft alleen op je toestel en wordt niet meegenomen in cloud-back-ups. Zonder key werken de dag- en uurverwachting gewoon; alleen de radar en de neerslaggrafiek ontbreken dan.

Een geregistreerde key mag 1000 verzoeken per uur doen. Zwerk doet bij openen of verversen ongeveer 2 verzoeken plus 1 per nieuw radarbeeld, en downloadt alleen bestanden die nog niet in de cache staan (radarbeeld ±170 kB, verwachting ±1,8 MB).

## Bouwen

Benodigd: JDK 17 of nieuwer en de Android SDK (compileSdk 37.1, wordt door Gradle automatisch geïnstalleerd als de licenties geaccepteerd zijn).

```bash
./gradlew assembleDebug        # debug-APK's in app/build/outputs/apk/debug/
./gradlew assembleRelease      # release-APK's in app/build/outputs/apk/release/
./gradlew testDebugUnitTest    # unit-tests
```

Er wordt per processortype een APK gebouwd (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`), plus een universele APK die op alle toestellen werkt. Een APK per processortype is ongeveer 15 MB, de universele ongeveer 50 MB. Bijna alle moderne telefoons hebben `arm64-v8a`.

De `versionCode` per APK is `versionCode × 10 + ABI-code`:

| APK | ABI-code |
| --- | --- |
| universeel | 0 |
| armeabi-v7a | 1 |
| x86 | 2 |
| arm64-v8a | 3 |
| x86_64 | 4 |

Voor ontwikkeling kun je je eigen key in `local.properties` zetten (dit bestand staat niet in git). Alleen debug-builds gebruiken hem; release-builds bevatten nooit een key.

```properties
knmi.apiKey=JOUW_KEY
```

### Bouwen voor één processortype

```bash
./gradlew assembleRelease -PtargetAbi=arm64-v8a
```

Dit levert alleen de APK voor dat type op, zonder universele APK. F-Droid gebruikt dit om per processortype te bouwen.

### Release-APK's ondertekenen

Zonder signing-configuratie zijn release-APK's ongetekend. Voor eigen releases (bijvoorbeeld op GitHub) maak je eenmalig een keystore aan en zet je een `keystore.properties` in de hoofdmap van het project. Beide staan in `.gitignore`.

```bash
keytool -genkeypair -v -keystore zwerk-release.jks -alias zwerk -keyalg RSA -keysize 4096 -validity 10000
```

```properties
storeFile=zwerk-release.jks
storePassword=...
keyAlias=zwerk
keyPassword=...
```

Bewaar de keystore en de wachtwoorden goed: zonder deze key kun je geen updates meer uitbrengen voor wie de app via GitHub heeft geïnstalleerd. F-Droid tekent zijn eigen builds en heeft deze key niet nodig.

## F-Droid

Het recept voor F-Droid staat in [`fdroid/io.github.wouter075.zwerk.yml`](fdroid/io.github.wouter075.zwerk.yml). Beschrijvingen, icoon en screenshots staan in `fastlane/metadata/android/` en worden door F-Droid automatisch opgepikt.

Een nieuwe versie uitbrengen:

1. Verhoog `versionCode` en `versionName` in `app/build.gradle.kts`.
2. Voeg changelogs toe in `fastlane/metadata/android/*/changelogs/` voor `versionCode × 10 + 0…4`.
3. Commit en maak een tag `vX.Y.Z`. F-Droid ziet de nieuwe tag en bouwt de versie automatisch.

## Techniek

- Kotlin, Jetpack Compose (Material 3), minSdk 26
- [MapLibre Native](https://maplibre.org) voor de kaart, [jHDF](https://github.com/jamesmudd/jhdf) voor de KNMI HDF5-bestanden
- OkHttp, kotlinx.serialization, DataStore
- Locatie via Android `LocationManager` (geen Google Play Services)

De KNMI-radar staat in een polair-stereografisch grid van 700×765 km. `RadarOverlayRenderer` projecteert dat per pixel naar Web Mercator, zodat de overlay precies op de kaart valt.

## Licentie

[GPL-3.0](LICENSE)
