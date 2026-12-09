# Guía didáctica / Didactic guide / Gida didaktikoa / Guía didáutica (Bable/Asturianu)

Esta guía explica qué hace el proyecto, cómo funciona y cómo usarlo, en cuatro lenguas.

---

## 1. Español

### ¿Qué es este proyecto?
`DirectorioCM` es un script que consulta el **portal de datos abiertos de la Comunidad de Madrid** (`datos.comunidad.madrid`) y extrae registros con datos de contacto: nombre del centro/organismo, teléfono, correo electrónico, dirección, localidad y tipo o referencia.

Está pensado como ejemplo práctico de:
- Consumo de una API pública (CKAN).
- Descarga y parseo de datos JSON/CSV.
- Normalización de campos (por ejemplo, teléfonos y correos).
- Exportación de resultados en tabla, CSV o JSON.

### ¿De dónde salen los datos?
De conjuntos de datos públicos publicados por la Comunidad de Madrid. El script:
1. Busca en el catálogo un conjunto de datos que coincida con tu consulta (`--query`).
2. Selecciona el recurso descargable (prefiere JSON, si no CSV).
3. Descarga el recurso y mapea columnas/campos a un modelo de contacto común.
4. Muestra o guarda el resultado.

> Importante: no todos los datasets incluyen una "persona de referencia" nominal. El campo `tipo_referencia` recoge el tipo/categoría o, si existe, la referencia/responsable disponible en los datos.

### Requisitos
- **Java (Linux/Windows):** JDK 11 o superior (`java` y `javac`).
- **.NET (Windows/Linux):** .NET SDK (el proyecto usa `net10.0`, puedes ajustarlo si tu SDK es otro).
- Conexión a Internet.

### Cómo ejecutarlo
#### Linux (Java)
```bash
./scripts/run-java.sh --query "directorio bibliotecas" --limit 10
./scripts/run-java.sh --query "biblioteca" --format csv --output contactos.csv
```

#### Linux (.NET)
```bash
./scripts/run-dotnet.sh --query "directorio bibliotecas" --limit 10
```

#### Windows
```bat
scripts\run-java.bat --query "directorio bibliotecas" --limit 10
scripts\run-dotnet.bat --query "directorio bibliotecas" --limit 10
```

### Opciones
- `--query <texto>`: qué buscar en el catálogo (por defecto `directorio bibliotecas`).
- `--limit <n>`: cuántos registros mostrar (0 = todos).
- `--format <table|csv|json>`: formato de salida.
- `--output <fichero>`: guardar el resultado en un fichero.
- `--help`: ayuda.

### Cómo funciona por dentro (resumen didáctico)
- **Búsqueda:** llama a `package_search` de la API CKAN.
- **Selección inteligente:** puntúa datasets para preferir los que parecen "directorios" y contienen detalles de contacto.
- **Parseo:** la versión Java incluye un parser JSON mínimo (sin dependencias externas); la versión .NET usa `System.Text.Json`.
- **Mapeo de campos:** busca nombres de campo habituales (`telefono`, `mail`, `direccion`, `nombre_biblioteca`, etc.) de forma tolerante a mayúsculas/acentos.
- **Normalización:** limpia espacios y separa teléfonos concatenados.

### Problemas comunes
- **No hay Internet / timeout:** comprueba la conexión y que `datos.comunidad.madrid` sea accesible.
- **La consulta no devuelve contactos:** prueba con `--query "directorio bibliotecas"`.
- **Java no encontrado:** instala un JDK y verifica con `javac -version`.
- **.NET no encontrado:** instala el SDK y verifica con `dotnet --version`.

---

## 2. English

### What is this project?
`DirectorioCM` is a script that queries the **Madrid Region open data portal** (`datos.comunidad.madrid`) and extracts records containing contact details: organization/center name, phone number, email, address, locality, and type/reference.

It is intended as a practical example of:
- Consuming a public API (CKAN).
- Downloading and parsing JSON/CSV data.
- Normalizing fields (e.g., phone numbers and emails).
- Exporting results as a table, CSV, or JSON.

### Where does the data come from?
From public datasets published by the Community of Madrid. The script:
1. Searches the catalog for a dataset matching your query (`--query`).
2. Picks a downloadable resource (prefers JSON, falls back to CSV).
3. Downloads the resource and maps columns/fields to a common contact model.
4. Prints or saves the result.

> Important: not every dataset includes a named "contact person". The `tipo_referencia` field captures the type/category or, when present, the responsible/reference person available in the data.

### Requirements
- **Java (Linux/Windows):** JDK 11+ (`java` and `javac`).
- **.NET (Windows/Linux):** .NET SDK (the project targets `net10.0`; adjust if your SDK differs).
- Internet access.

### How to run
#### Linux (Java)
```bash
./scripts/run-java.sh --query "directorio bibliotecas" --limit 10
./scripts/run-java.sh --query "biblioteca" --format csv --output contacts.csv
```

#### Linux (.NET)
```bash
./scripts/run-dotnet.sh --query "directorio bibliotecas" --limit 10
```

#### Windows
```bat
scripts\run-java.bat --query "directorio bibliotecas" --limit 10
scripts\run-dotnet.bat --query "directorio bibliotecas" --limit 10
```

### Options
- `--query <text>`: what to search for in the catalog (default: `directorio bibliotecas`).
- `--limit <n>`: how many records to show (0 = all).
- `--format <table|csv|json>`: output format.
- `--output <file>`: save the result to a file.
- `--help`: show help.

### How it works (learning summary)
- **Search:** calls the CKAN `package_search` API.
- **Smart selection:** scores datasets to prefer "directory-like" ones with actual contact details.
- **Parsing:** the Java version includes a minimal JSON parser (no external dependencies); the .NET version uses `System.Text.Json`.
- **Field mapping:** looks up common field names (`telefono`, `mail`, `direccion`, `nombre_biblioteca`, etc.) in a case/accent-tolerant way.
- **Normalization:** trims whitespace and splits concatenated phone numbers.

### Common issues
- **No internet / timeout:** check connectivity and that `datos.comunidad.madrid` is reachable.
- **Query returns no contacts:** try `--query "directorio bibliotecas"`.
- **Java not found:** install a JDK and verify with `javac -version`.
- **.NET not found:** install the SDK and verify with `dotnet --version`.

---

## 3. Euskara

### Zer da proiektu hau?
`DirectorioCM` **Madrilgo Erkidegoko datu irekien ataria** (`datos.comunidad.madrid`) kontsultatzen duen script bat da, eta harremanetarako datuak dituzten erregistroak ateratzen ditu: zentro/erakundearen izena, telefonoa, helbide elektronikoa, helbidea, udalerria eta mota/erreferentzia.

Helburu didaktikoarekin egindako adibide praktikoa da:
- API publiko bat kontsumitzea (CKAN).
- JSON/CSV datuak deskargatu eta parseatzea.
- Eremuak normalizatzea (telefonoak, posta elektronikoak, etab.).
- Emaitzak taula, CSV edo JSON formatuan esportatzea.

### Nondik datoz datuak?
Madrilgo Erkidegoak argitaratutako datu multzo publikoetatik. Scriptak honako pausoak egiten ditu:
1. Katalogoan zure kontsultarekin bat datorren datu multzoa bilatzen du (`--query`).
2. Deskargatzeko baliabidea aukeratzen du (JSON lehenetsi, bestela CSV).
3. Baliabidea deskargatu eta eremuak kontaktu-eredu komun batera mapatzen ditu.
4. Emaitza pantailan erakutsi edo fitxategi batean gordetzen du.

> Ohar garrantzitsua: datu multzo guztiek ez dute "kontaktu-pertsona" izendunik. `tipo_referencia` eremuak mota/kategoria jasotzen du, edo datuetan badago, arduradun/erreferentzia.

### Baldintzak
- **Java (Linux/Windows):** JDK 11+ (`java` eta `javac`).
- **.NET (Windows/Linux):** .NET SDK (proiektuak `net10.0` erabiltzen du; zure SDKaren arabera egokitu daiteke).
- Interneteko konexioa.

### Nola exekutatu
#### Linux (Java)
```bash
./scripts/run-java.sh --query "directorio bibliotecas" --limit 10
./scripts/run-java.sh --query "biblioteca" --format csv --output kontaktuak.csv
```

#### Linux (.NET)
```bash
./scripts/run-dotnet.sh --query "directorio bibliotecas" --limit 10
```

#### Windows
```bat
scripts\run-java.bat --query "directorio bibliotecas" --limit 10
scripts\run-dotnet.bat --query "directorio bibliotecas" --limit 10
```

### Aukerak
- `--query <testua>`: katalogoan zer bilatu (lehenetsia: `directorio bibliotecas`).
- `--limit <n>`: zenbat erregistro erakutsi (0 = denak).
- `--format <table|csv|json>`: irteerako formatua.
- `--output <fitxategia>`: emaitza fitxategi batean gordetzea.
- `--help`: laguntza.

### Nola funtzionatzen du (laburpena)
- **Bilaketa:** CKAN `package_search` APIa deitzen du.
- **Hautaketa adimenduna:** "direktorio" antzeko datu multzoak lehenesten ditu, benetako kontaktu-datuak dituztenak.
- **Parseatzea:** Java bertsioak JSON parser minimo bat dauka (kanpo-mendekotasunik gabe); .NET bertsioak `System.Text.Json` erabiltzen du.
- **Eremuen mapaketa:** ohiko eremu-izenak bilatzen ditu (`telefono`, `mail`, `direccion`, etab.), maiuskula/minuskula eta azentuak kontuan hartu gabe.
- **Normalizazioa:** zuriuneak garbitu eta elkartutako telefonoak banatzen ditu.

### Ohiko arazoak
- **Internetik ez / denbora-muga:** egiaztatu konexioa eta `datos.comunidad.madrid` eskuragarri dagoela.
- **Kontsultak ez du kontakturik itzultzen:** probatu `--query "directorio bibliotecas"`.
- **Java ez da aurkitu:** instalatu JDK bat eta egiaztatu `javac -version` komandoarekin.
- **.NET ez da aurkitu:** instalatu SDK eta egiaztatu `dotnet --version` komandoarekin.

---

## 4. Bable / Asturianu

### ¿Qué ye esti proyeutu?
`DirectorioCM` ye un script que consulta'l **portal de datos abiertos de la Comunidá de Madrid** (`datos.comunidad.madrid`) y saca rexistros con datos de contautu: nome del centru/organismu, teléfonu, corréu electrónicu, direición, llocalidá y tipu o referencia.

Ye un exemplu práuticu con enfotu didáuticu pa:
- Consumir una API pública (CKAN).
- Descargar y lleer datos en JSON/CSV.
- Normalizar campos (por exemplu, teléfonos y correos).
- Esportar resultaos en tabla, CSV o JSON.

### ¿D'ónde salen los datos?
De conxuntos de datos públicos publicaos pola Comunidá de Madrid. El script fai esto:
1. Gueta nel catálogu un conxuntu de datos que case cola to consulta (`--query`).
2. Escueye'l recursu descargable (prefier JSON y, si non, CSV).
3. Descarga'l recursu y mapea los campos a un modelu de contautu común.
4. Amuesa o guarda'l resultáu.

> Importante: non tolos conxuntos traen una "persona de referencia" col nome. El campu `tipo_referencia` recueye'l tipu/categoría o, si esiste, la referencia/responsable que venga nos datos.

### Requisitos
- **Java (Linux/Windows):** JDK 11 o superior (`java` y `javac`).
- **.NET (Windows/Linux):** .NET SDK (el proyeutu usa `net10.0`; pues axustalo si'l to SDK ye otru).
- Conexón a Internet.

### Cómo executalo
#### Linux (Java)
```bash
./scripts/run-java.sh --query "directorio bibliotecas" --limit 10
./scripts/run-java.sh --query "biblioteca" --format csv --output contactos.csv
```

#### Linux (.NET)
```bash
./scripts/run-dotnet.sh --query "directorio bibliotecas" --limit 10
```

#### Windows
```bat
scripts\run-java.bat --query "directorio bibliotecas" --limit 10
scripts\run-dotnet.bat --query "directorio bibliotecas" --limit 10
```

### Opciones
- `--query <testu>`: qué guetar nel catálogu (por defectu `directorio bibliotecas`).
- `--limit <n>`: cuántos rexistros amosar (0 = toos).
- `--format <table|csv|json>`: formatu de salida.
- `--output <ficheru>`: guardar el resultáu nun ficheru.
- `--help`: amosar l'ayuda.

### Cómo funciona per dientro (resume didáuticu)
- **Gueta:** llama a `package_search` de l'API CKAN.
- **Seleición intelixente:** puntúa los conxuntos pa preferir los que paecen "directorios" y tienen datos de contautu reales.
- **Llectura/parseo:** la versión Java trai un parser JSON mínimu (ensin dependencies esternes); la versión .NET usa `System.Text.Json`.
- **Mapéu de campos:** busca nomes de campu habituales (`telefono`, `mail`, `direccion`, etc.) ensin depender de mayúscules o acentos.
- **Normalización:** llimpia espacios y separta teléfonos que vengan xuntos.

### Problemes habituales
- **Nun hai Internet / timeout:** revisa la conexón y que `datos.comunidad.madrid` tea accesible.
- **La consulta nun da contautos:** prueba con `--query "directorio bibliotecas"`.
- **Nun s'atopa Java:** instala un JDK y comprueba con `javac -version`.
- **Nun s'atopa .NET:** instala'l SDK y comprueba con `dotnet --version`.
