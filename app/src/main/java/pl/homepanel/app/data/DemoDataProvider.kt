package pl.homepanel.app.data

object DemoDataProvider {

    fun initialEntities(): Map<String, HaEntity> = listOf(
        // Oświetlenie (z obsługą jasności i temperatury barwowej CCT)
        HaEntity(
            entityId = "light.salon_lampa_glowna",
            state = "on",
            friendlyName = "Ściemniacz",
            brightness = 185,
            colorTempKelvin = 3200,
            area = "Salon"
        ),
        HaEntity(
            entityId = "light.salon_kinkiety",
            state = "on",
            friendlyName = "Kinkiety Salon",
            brightness = 140,
            colorTempKelvin = 2900,
            area = "Salon"
        ),
        HaEntity(
            entityId = "light.kuchnia_led",
            state = "on",
            friendlyName = "Taśma LED Kuchnia",
            brightness = 210,
            colorTempKelvin = 4000,
            area = "Kuchnia"
        ),
        HaEntity(
            entityId = "light.sypialnia_glowna",
            state = "off",
            friendlyName = "Sypialnia główna",
            brightness = 0,
            colorTempKelvin = 2700,
            area = "Sypialnia"
        ),
        HaEntity(
            entityId = "light.korytarz",
            state = "off",
            friendlyName = "Korytarz",
            brightness = 0,
            area = "Korytarz"
        ),
        HaEntity(
            entityId = "light.lazienka",
            state = "off",
            friendlyName = "Łazienka",
            brightness = 0,
            area = "Łazienka"
        ),

        // Przełączniki
        HaEntity(
            entityId = "switch.salon_tv",
            state = "on",
            friendlyName = "Telewizor Salon",
            area = "Salon"
        ),
        HaEntity(
            entityId = "switch.ekspres_kawa",
            state = "on",
            friendlyName = "Ekspres do kawy",
            area = "Kuchnia"
        ),
        HaEntity(
            entityId = "switch.rekuperator_boost",
            state = "on",
            friendlyName = "Rekuperator",
            area = "Kotłownia"
        ),
        HaEntity(
            entityId = "switch.gniazdko_taras",
            state = "off",
            friendlyName = "Gniazdko Taras",
            area = "Taras"
        ),

        // Rolety / zasłony
        HaEntity(
            entityId = "cover.salon_zaslony",
            state = "open",
            friendlyName = "Somfy Zasłony",
            currentPosition = 85,
            area = "Salon"
        ),
        HaEntity(
            entityId = "cover.sypialnia_roleta",
            state = "open",
            friendlyName = "Roleta Sypialnia",
            currentPosition = 100,
            area = "Sypialnia"
        ),
        HaEntity(
            entityId = "cover.kuchnia_roleta",
            state = "closed",
            friendlyName = "Roleta Kuchnia",
            currentPosition = 0,
            area = "Kuchnia"
        ),

        // Ogrzewanie / Termostaty
        HaEntity(
            entityId = "climate.salon",
            state = "heat",
            friendlyName = "Ogrzewanie Salon",
            currentTemperature = 23.0,
            targetTemperature = 22.5,
            area = "Salon"
        ),
        HaEntity(
            entityId = "climate.sypialnia",
            state = "heat",
            friendlyName = "Ogrzewanie Sypialnia",
            currentTemperature = 20.5,
            targetTemperature = 20.0,
            area = "Sypialnia"
        ),
        HaEntity(
            entityId = "climate.kuchnia",
            state = "heat",
            friendlyName = "Ogrzewanie Kuchnia",
            currentTemperature = 22.2,
            targetTemperature = 21.5,
            area = "Kuchnia"
        ),

        // Odtwarzacz mediów
        HaEntity(
            entityId = "media_player.salon_spotify",
            state = "playing",
            friendlyName = "Głośnik Salon",
            volumeLevel = 0.42f,
            mediaTitle = "Ambient Evening",
            mediaArtist = "Home Playlist",
            area = "Salon"
        ),

        // Kamera i dzwonek
        HaEntity(
            entityId = "camera.wejscie",
            state = "streaming",
            friendlyName = "Kamera Wejście",
            area = "Wejście"
        ),
        HaEntity(
            entityId = "binary_sensor.dzwonek",
            state = "off",
            friendlyName = "Dzwonek do drzwi",
            area = "Wejście"
        ),

        // Energia i Fotowoltaika
        HaEntity(
            entityId = "sensor.moc_domu",
            state = "1420",
            friendlyName = "Pobór mocy",
            unitOfMeasurement = "W",
            area = "Rozdzielnia"
        ),
        HaEntity(
            entityId = "sensor.pv_produkcja",
            state = "3250",
            friendlyName = "Produkcja PV",
            unitOfMeasurement = "W",
            area = "Dach"
        ),
        HaEntity(
            entityId = "sensor.energia_dzis",
            state = "14.8",
            friendlyName = "Energia dziś",
            unitOfMeasurement = "kWh",
            area = "Rozdzielnia"
        ),

        // Kalendarz i lista zadań
        HaEntity(
            entityId = "calendar.dom",
            state = "on",
            friendlyName = "Kalendarz Domowy",
            area = "Dom",
            attributes = mapOf("message" to "Przegląd pieca • jutro 10:00")
        ),
        HaEntity(
            entityId = "todo.lista_zakupow",
            state = "3",
            friendlyName = "Lista zakupów (3)",
            area = "Kuchnia",
            attributes = mapOf("summary" to "Mleko, chleb, kawa ziarnista")
        ),

        // Pogoda i czujniki
        HaEntity(
            entityId = "weather.dom",
            state = "partlycloudy",
            friendlyName = "Pogoda Dom",
            currentTemperature = 4.0,
            attributes = mapOf("humidity" to "68")
        ),
        HaEntity(
            entityId = "sensor.temperatura_salon",
            state = "23.0",
            friendlyName = "Temperatura Salon",
            unitOfMeasurement = "°C",
            area = "Salon"
        ),
        HaEntity(
            entityId = "sensor.wilgotnosc_salon",
            state = "48",
            friendlyName = "Wilgotność Salon",
            unitOfMeasurement = "%",
            area = "Salon"
        ),
        HaEntity(
            entityId = "binary_sensor.drzwi_wejsciowe",
            state = "off",
            friendlyName = "Drzwi wejściowe",
            area = "Korytarz"
        ),
        HaEntity(
            entityId = "binary_sensor.czujnik_ruchu_salon",
            state = "on",
            friendlyName = "Czujnik ruchu Salon",
            area = "Salon"
        ),

        // Centrala alarmowa
        HaEntity(
            entityId = "alarm_control_panel.dom",
            state = "disarmed",
            friendlyName = "Alarm Dom",
            area = "Dom"
        ),

        // Sceny
        HaEntity(
            entityId = "scene.wieczorny_relaks",
            state = "scening",
            friendlyName = "Wieczorny relaks",
            area = "Salon"
        ),
        HaEntity(
            entityId = "scene.kino_domowe",
            state = "scening",
            friendlyName = "Kino domowe",
            area = "Salon"
        ),
        HaEntity(
            entityId = "scene.tryb_pracy",
            state = "scening",
            friendlyName = "Tryb pracy",
            area = "Gabinet"
        ),
        HaEntity(
            entityId = "scene.goscie",
            state = "scening",
            friendlyName = "Goście",
            area = "Salon"
        ),
        HaEntity(
            entityId = "scene.dobranoc",
            state = "scening",
            friendlyName = "Dobranoc",
            area = "Dom"
        )
    ).associateBy { it.entityId }

    fun demoForecast(): List<DailyForecast> = listOf(
        DailyForecast("Dziś", "partlycloudy", 4.0, -1.0, 15, 0.2, 14.0, "W", 68, 1018, 45, 1.4, 1.5),
        DailyForecast("Pon, 21 gru", "sunny", 5.0, -2.0, 5, 0.0, 10.0, "SW", 58, 1023, 15, 1.8, 3.0),
        DailyForecast("Wt, 22 gru", "cloudy", 3.0, 0.0, 25, 0.6, 18.0, "NW", 74, 1014, 82, 0.8, 0.0),
        DailyForecast("Śr, 23 gru", "rainy", 4.0, 1.0, 75, 5.4, 24.0, "W", 88, 1004, 96, 0.5, 0.5),
        DailyForecast("Czw, 24 gru", "snowy", 1.0, -4.0, 65, 3.2, 16.0, "N", 84, 1009, 90, 0.6, -3.5),
        DailyForecast("Pt, 25 gru", "partlycloudy", 0.0, -6.0, 10, 0.0, 11.0, "NE", 64, 1021, 35, 1.5, -2.5),
        DailyForecast("Sob, 26 gru", "sunny", 2.0, -5.0, 5, 0.0, 9.0, "E", 55, 1026, 10, 1.9, 0.5)
    )

    fun demoHistory(entityId: String): List<HistoryPoint> {
        val base = when {
            entityId.contains("moc") -> 1200.0
            entityId.contains("pv") -> 1800.0
            entityId.contains("wilgot") -> 48.0
            else -> 22.0
        }
        val amp = when {
            entityId.contains("moc") -> 650.0
            entityId.contains("pv") -> 1500.0
            else -> 1.6
        }
        return (0..11).map { idx ->
            val hour = String.format("%02d:00", idx * 2)
            val wave = kotlin.math.sin(idx * 0.55) * amp
            HistoryPoint(hour, kotlin.math.max(0.0, base + wave))
        }
    }
}
