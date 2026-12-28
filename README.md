# Dishly

Android aplikacija za recepte.

## Pokretanje

Preduslov za novi Firebase projekat: omogućiti prijavu putem **Email/Password**, kreirati Cloud Firestore bazu `(default)` i objaviti [pravila pristupa](firestore.rules).

1. Iz Firebase konzole preuzeti konfiguracioni fajl `google-services.json` za paket `com.dishly` i postaviti ga u direktorijum `app/`.
2. Otvoriti projekat u Android Studiju, sinhronizovati ga sa Gradle konfiguracijom (**Sync Project with Gradle Files**), a zatim pokrenuti aplikaciju (**Run**).

## Tehnologije i koncepti

- **Android:** Java, XML, Material Design 3, Gradle Kotlin DSL
- **Firebase:** Authentication, Cloud Firestore, Security Rules
- **Arhitektura:** jedna aktivnost, fragmenti, MVVM i LiveData
- **Slojevi:** `ui` (prikaz), `domain` (modeli, pravila i interfejsi repozitorijuma), `data` (implementacije i Firebase)
- **Lokalizacija:** srpski i engleski
