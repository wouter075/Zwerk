<p align="center">
  <img src="img/logo_text.jpg" width="600" alt="Zwerk – buienradar alternatief">
</p>

Een open-source buienradar voor Android. Geen advertenties, geen tracking, geen Google Play Services. Website: [zwerk.app](https://zwerk.app).

- **Radarkaart** van Nederland met de buien van het afgelopen uur en de verwachting voor de komende 2 uur, als animatie.
- **Neerslaggrafiek** voor jouw locatie: hoeveel mm/u er de komende 2 uur valt, per 5 minuten.
- **Verwachting per dag** voor 10 dagen. Tik op een dag voor het verloop per uur (temperatuur, neerslag, wind).
- **Widget** voor het startscherm: droog of regen op je locatie, en bij genoeg ruimte de neerslaggrafiek. Doorzichtigheid en tekstkleur zijn instelbaar. Gebruikt de laatst bekende locatie uit de app, dus geen locatietoestemming op de achtergrond nodig.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_radar.png" width="200" alt="Radarkaart met neerslaggrafiek">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_verwachting_radar.png" width="200" alt="Neerslagverwachting over een uur">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_dagen.png" width="200" alt="Verwachting per dag">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_dagverloop.png" width="200" alt="Verloop per uur">
</p>

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_widget.png" width="400" alt="Widget met de neerslag voor de komende 2 uur">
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

Een geregistreerde key mag 1000 verzoeken per uur doen. Zwerk doet bij openen of verversen ongeveer 2 verzoeken plus 1 per nieuw radarbeeld, en downloadt alleen bestanden die nog niet in de cache staan (radarbeeld ±170 kB, verwachting ±1,8 MB). De widget ververst elk kwartier met 1 verzoek plus 1 download als er een nieuwe verwachting is.

## Techniek

- Kotlin, Jetpack Compose (Material 3), minSdk 26
- [MapLibre Native](https://maplibre.org) voor de kaart, [jHDF](https://github.com/jamesmudd/jhdf) voor de KNMI HDF5-bestanden
- OkHttp, kotlinx.serialization, DataStore
- Jetpack Glance en WorkManager voor de widget
- Locatie via Android `LocationManager` (geen Google Play Services)

De KNMI-radar staat in een polair-stereografisch grid van 700×765 km. `RadarOverlayRenderer` projecteert dat per pixel naar Web Mercator, zodat de overlay precies op de kaart valt.

## Licentie

[GPL-3.0](LICENSE)
