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

Dokument `profiles/{uid}/reportKeys/{targetId}` povezuje sadržaj sa poslednjom prijavom i sprečava duplikate.

## Upravljanje prijavama (9.1)

Pre pokretanja objaviti pravila iz ove grane. Prikaz recepta zavisi od čitanja dokumenata iz kolekcije `moderation`. Koristiti verifikovani nalog sa profilom i Firebase Auth privilegijom `admin: true`, kao za katalog. Ako je privilegija tek dodeljena, ponovo se prijaviti.

U meniju **Profil → ⋯ → Upravljanje prijavama** izabrati aktivnu prijavu. Administrator može da je prihvati sa uklanjanjem sadržaja ili bez njega. Odbijanje zahteva obrazloženje do 500 znakova. Odluka i eventualno uklanjanje se upisuju u istoj transakciji. Podnosilac dobija obaveštenje u aplikaciji. Kartica **Obrađene** prikazuje prihvaćene i odbijene prijave. Povučene prijave ostaju u ličnoj istoriji podnosioca.

Uklanjanjem komentara brišu se i njegovi prilozi. Za prijavu pojedinačne fotografije uklanja se samo odgovarajuća slika. Za profilnu sliku brišu se i original i javna kopija. Aplikacija proverava sadržaj ponovo pre uklanjanja.

Recept i naslovna slika su ugrađeni u aplikaciju. Njihovo uklanjanje ih sakriva svim korisnicima ove verzije pomoću dokumenata `moderation/recipe-lemon-chicken-orzo` i `moderation/cover-lemon-chicken-orzo-v1`. Za proveru uklanjanja koristiti testni projekat jer je to trenutno jedini recept. Profil ostaje dostupan i kada je recept sakriven.

Za proveru pravila pokrenuti lokalni Firestore emulator sa `firestore.rules`, ID projekta `demo-dishly` i portom `18435`, zatim pokrenuti `python tests/report_rules.py`. Test koristi samo lokalni emulator.
