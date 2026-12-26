# Dishly 3.2 – Administratorski katalog

## Lokalno pokretanje

Potrebni su Node.js, JDK 21, Android SDK i pokrenut Android emulator. Komande su za PowerShell iz korena projekta. Prvi terminal ostaje otvoren. Koristi se lokalni projekat `demo-dishly`, bez prijave u cloud.

```powershell
npx.cmd -y firebase-tools@14.27.0 emulators:start --only "auth,firestore" --project demo-dishly
```

U drugom terminalu pokreni sledeće komande za jedan povezan Android uređaj.

```powershell
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
node tools/catalog-emulator.mjs
.\gradlew.bat :app:installDebug
adb shell am start -n com.example.dishly/.CatalogEmulatorLogin --es account admin
```

Na uvodnom ekranu otvori „Upravljanje katalogom“. Zameni `admin` sa `user` da proveriš običan nalog. Ulaz preko ADB-a postoji samo u debug verziji. Skripta priprema testne naloge, podatke i predloge. Uloga dolazi iz tokena lokalnog Auth emulatora. Release očekuje zajedničku Firebase konfiguraciju i prijavljenu sesiju iz funkcionalnosti 1.

Firestore podaci opstaju pri zatvaranju i ponovnom pokretanju Android aplikacije. Lokalni emulator podrazumevano gubi podatke kada se ugasi. Za čuvanje između sesija dodaj `--export-on-exit=./build/catalog-export` pri pokretanju i `--import=./build/catalog-export` pri sledećem pokretanju nakon uspešnog izvoza. ADB prosleđivanje ponovi kad restartuješ Android emulator.

## Ručna provera

- U svakoj grupi dodaj, pretraži i preimenuj stavku. Proveri prazno ime, 61 znak, duplikat sa razmacima i promenom veličine slova, kao i isti naziv u drugoj grupi.
- Odustani od brisanja, zatim potvrdi. Uključi „Obrisano“ i vrati stavku. Uporedi ID pre i posle.
- Otvori predlog, uredi naziv i sačuvaj. Ponovi pretragu nakon ponovnog pokretanja aplikacije.
- Rotiraj ekran tokom pretrage i unosa. Proveri dijalog sa otvorenom tastaturom i prikaz na srpskom i engleskom.
- Proveri da običan korisnik ne vidi ulaz.

## Dogovor za integraciju

- Zajednički Auth koristi boolean custom claim `admin`. Dodeljuje ga pouzdani server. Ako se uloga promeni, potreban je nov ID token. Katalog nije izvezena Android aktivnost.
- `catalog/{autoId}` sadrži `group` (meal, dish, diet, ingredient ili allergen), `name`, `folded`, `active`, `updatedAt` i `suggestionId`. Polja `usageCount` i `examples` su opcioni sažeci za prikaz iz pouzdanog izvora. Brojevi se ne izmišljaju ako sažetka nema.
- Recepti i namirnice čuvaju ID. Za novi izbor koristi upit sa `active == true`. Za postojeću vezu čitaj dokument po ID-ju i kada je arhiviran. Veza namirnica i alergena i izračunavanje alergena recepta ostaju u funkcionalnosti 3.
- `catalogNames/{group:folded}` čuva `itemId`. Transakcija menja stavku i rezervaciju zajedno. Rezervacija ostaje i posle mekog brisanja. Promena grupe je zabranjena da se sačuva značenje postojećih referenci.
- Za 3.3 pouzdani izvor priprema `catalogSuggestions/{id}` sa poljima `group`, `name`, opcionim `detail` i obaveznim `itemId: null`. ID ima 1–128 ASCII slova, cifara, crtica ili donjih crta. Dodavanje atomarno povezuje predlog sa novom stavkom. Slanje zahteva, promena kategorizacije namirnice, odluke i obaveštavanje nisu deo 3.2.
- Pre povezivanja na pravi Firebase tim treba da pregleda i spoji pravila iz ovog PR-a sa pravilima drugih funkcionalnosti. Nepokrivene putanje su podrazumevano zatvorene. Pravila nisu objavljena u produkciji.
