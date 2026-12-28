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

## Prijavljivanje sadržaja (9)

Pre korišćenja sa Firebase projektom objaviti ažurirani `firestore.rules`. Postojeće fotografije iz polja `profiles/{uid}.photo` kopiraju se u `avatars/{uid}` kada vlasnik otvori novu verziju aplikacije sa aktivnom sesijom. Ostala polja profila ostaju privatna.

Za ručnu proveru koristiti dva naloga. Prvi treba da postavi profilnu sliku i komentar sa fotografijom. Drugi može da prijavi komentar, prilog i avatar, kao i sam recept i naslovnu fotografiju preko zasebnih menija. U odeljku **Profil → Moje prijave** moguće je povući samo prijavu sa statusom `NEW`.

Dok nema administratorskog ekrana, na testnom projektu odluka se može simulirati promenom polja `status` u dokumentu `reports/{id}` na `ACCEPTED` ili `REJECTED`. Za odbijenu prijavu dodati tekstualno polje `rejectionReason`. Obaveštenje se prikazuje u aplikaciji. Dokument `profiles/{uid}/reportKeys/{targetId}` povezuje sadržaj sa poslednjom prijavom i sprečava duplikate.

Za proveru pravila pokrenuti lokalni Firestore emulator sa `firestore.rules`, ID projekta `demo-dishly` i portom `18435`, zatim pokrenuti `python tests/report_rules.py`. Test koristi samo lokalni emulator.
