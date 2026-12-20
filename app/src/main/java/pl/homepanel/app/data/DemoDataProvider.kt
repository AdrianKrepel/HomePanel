package pl.homepanel.app.data

object DemoDataProvider {

    fun initialEntities(): Map<String, HaEntity> = listOf(
        // Oświetlenie
        HaEntity(
            entityId = "light.salon_lampa_glowna",
            state = "on",
            friendlyName = "Ściemniacz",
            brightness = 185,
            area = "salon"
        ),
        HaEntity(
            entityId = "light.salon_kinkiety",
            state = "on",
            friendlyName = "Kinkiety Salon",
            brightness = 140,
            area = "salon"
        ),
        HaEntity(
            entityId = "light.kuchnia_led",
            state = "on",
            friendlyName = "Taśma LED Kuchnia",
            brightness = 210,
            area = "kuchnia"
        ),
        HaEntity(
            entityId = "light.sypialnia_glowna",
            state = "off",
            friendlyName = "Sypialnia główna",
            brightness = 0,
            area = "sypialnia"
        ),
        HaEntity(
            entityId = "light.korytarz",
            state = "off",
            friendlyName = "Korytarz",
            brightness = 0,
            area = "korytarz"
        ),
        HaEntity(
            entityId = "light.lazienka",
            state = "off",
            friendlyName = "Łazienka",
            brightness = 0,
            area = "łazienka"
        ),

        // Przełączniki
        HaEntity(
            entityId = "switch.salon_tv",
            state = "on",
            friendlyName = "Telewizor Salon",
            area = "salon"
        ),
        HaEntity(
            entityId = "switch.ekspres_kawa",
            state = "on",
            friendlyName = "Ekspres do kawy",
            area = "kuchnia"
        ),
        HaEntity(
            entityId = "switch.rekuperator_boost",
            state = "on",
            friendlyName = "Rekuperator",
            area = "kotłownia"
        ),
        HaEntity(
            entityId = "switch.gniazdko_taras",
            state = "off",
            friendlyName = "Gniazdko Taras",
            area = "taras"
        ),

        // Rolety / zasłony
        HaEntity(
            entityId = "cover.salon_zaslony",
            state = "open",
            friendlyName = "Somfy Zasłony",
            currentPosition = 85,
            area = "salon"
        ),
        HaEntity(
            entityId = "cover.sypialnia_roleta",
            state = "open",
            friendlyName = "Roleta Sypialnia",
            currentPosition = 100,
            area = "sypialnia"
        ),
        HaEntity(
            entityId = "cover.kuchnia_roleta",
            state = "closed",
            friendlyName = "Roleta Kuchnia",
            currentPosition = 0,
            area = "kuchnia"
        ),

        // Ogrzewanie / Termostaty
        HaEntity(
            entityId = "climate.salon",
            state = "heat",
            friendlyName = "Ogrzewanie Salon",
            currentTemperature = 23.0,
            targetTemperature = 22.5,
            area = "salon"
        ),
        HaEntity(
            entityId = "climate.sypialnia",
            state = "heat",
            friendlyName = "Ogrzewanie Sypialnia",
            currentTemperature = 20.5,
            targetTemperature = 20.0,
            area = "sypialnia"
        ),
        HaEntity(
            entityId = "climate.kuchnia",
            state = "heat",
            friendlyName = "Ogrzewanie Kuchnia",
            currentTemperature = 22.2,
            targetTemperature = 21.5,
            area = "kuchnia"
        ),

        // Pogoda i czujniki
        HaEntity(
            entityId = "weather.dom",
            state = "partlycloudy",
            friendlyName = "Pogoda Dom",
            currentTemperature = 23.0,
            attributes = mapOf("humidity" to "48")
        ),
        HaEntity(
            entityId = "sensor.temperatura_salon",
            state = "23.0",
            friendlyName = "Temperatura Salon",
            unitOfMeasurement = "°C",
            area = "salon"
        ),
        HaEntity(
            entityId = "sensor.wilgotnosc_salon",
            state = "48",
            friendlyName = "Wilgotność Salon",
            unitOfMeasurement = "%",
            area = "salon"
        ),
        HaEntity(
            entityId = "binary_sensor.drzwi_wejsciowe",
            state = "off",
            friendlyName = "Drzwi wejściowe",
            area = "korytarz"
        ),
        HaEntity(
            entityId = "binary_sensor.czujnik_ruchu_salon",
            state = "on",
            friendlyName = "Czujnik ruchu Salon",
            area = "salon"
        ),

        // Centrala alarmowa
        HaEntity(
            entityId = "alarm_control_panel.dom",
            state = "disarmed",
            friendlyName = "Alarm Dom"
        ),

        // Sceny
        HaEntity(
            entityId = "scene.wieczorny_relaks",
            state = "scening",
            friendlyName = "Wieczorny relaks"
        ),
        HaEntity(
            entityId = "scene.kino_domowe",
            state = "scening",
            friendlyName = "Kino domowe"
        ),
        HaEntity(
            entityId = "scene.tryb_pracy",
            state = "scening",
            friendlyName = "Tryb pracy"
        ),
        HaEntity(
            entityId = "scene.goscie",
            state = "scening",
            friendlyName = "Goście"
        ),
        HaEntity(
            entityId = "scene.dobranoc",
            state = "scening",
            friendlyName = "Dobranoc"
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
}
