# DirectorioCM — Contactos y referencias (Comunidad de Madrid)

Script para buscar y extraer **datos de contacto** (nombre, teléfono, email, dirección, localidad) y, cuando el conjunto de datos lo incluye, el campo de **tipo/persona de referencia** desde el portal de datos abiertos de la Comunidad de Madrid (`datos.comunidad.madrid`, API CKAN).

Incluye dos implementaciones equivalentes:
- **Java (Linux/multiplataforma):** `src/java/DirectorioCM.java`
- **.NET / C# (Windows, también Linux):** `src/dotnet/DirectorioCM/`

> Nota importante: el portal de datos abiertos publica conjuntos de datos (bibliotecas, centros, servicios, etc.). No todos los conjuntos contienen nombres de personas de contacto individuales; cuando existe, el script mapea campos como `responsable`/`persona_referencia` al campo `tipo_referencia`. En el caso de bibliotecas, se obtienen datos de contacto oficiales (teléfono, email, dirección).

## Requisitos

### Versión Java (Linux)
- Java JDK 11+ (`javac` y `java`)
- Acceso a Internet

### Versión .NET (Windows / Linux)
- .NET SDK 10.0+ (o compatible con el proyecto)
- Acceso a Internet

## Uso rápido

### Linux (Java)
```bash
./scripts/run-java.sh --query "directorio bibliotecas" --limit 10
./scripts/run-java.sh --query "biblioteca" --limit 5 --format csv --output contactos.csv
./scripts/run-java.sh --query "directorio bibliotecas" --format json --output contactos.json
```

### Linux (.NET)
```bash
./scripts/run-dotnet.sh --query "directorio bibliotecas" --limit 10
```

### Windows (Java)
```bat
scripts\run-java.bat --query "directorio bibliotecas" --limit 10
scripts\run-java.bat --query "directorio bibliotecas" --format csv --output contactos.csv
```

### Windows (.NET)
```bat
scripts\run-dotnet.bat --query "directorio bibliotecas" --limit 10
```

## Opciones

| Opción | Descripción | Valor por defecto |
|---|---|---|
| `--query <texto>` | Término de búsqueda en el catálogo de datos abiertos | `directorio bibliotecas` |
| `--limit <n>` | Máximo de registros a mostrar (`0` = sin límite) | `10` |
| `--format <fmt>` | Formato de salida: `table`, `csv`, `json` | `table` |
| `--output <fichero>` | Guarda la salida en un fichero | (solo consola) |
| `--help` | Muestra la ayuda | — |

## Ejemplo de salida

```text
nombre                                     | telefono            | email                        | direccion              | localidad | tipo_referencia
-------------------------------------------+---------------------+------------------------------+------------------------+-----------+-------------------------------
Biblioteca Regional de Madrid "Joaquín ..."| 917288509 / 1728860 | biblio.regional@madrid.org   | C/ Ramírez de Prado: 3 | Madrid    | Biblioteca Regional
```

## Estructura del proyecto

```text
.
├── src/
│   ├── java/DirectorioCM.java              # Versión Java (una sola clase, sin dependencias externas)
│   └── dotnet/DirectorioCM/                 # Versión .NET (C#)
│       ├── DirectorioCM.csproj
│       └── Program.cs
├── scripts/
│   ├── run-java.sh / run-java.bat
│   └── run-dotnet.sh / run-dotnet.bat
├── docs/
│   └── GUIA_DIDACTICA.md                    # Guía didáctica (ES/EN/EU/AST/Bable)
├── .github/workflows/mirror-gitlab.yml      # Mirror automático GitHub -> GitLab
└── README.md
```

## Fuente de datos

- Portal: https://datos.comunidad.madrid
- API: CKAN Action API (`package_search`, recursos JSON/CSV)
- Ejemplo de dataset usado por defecto: "Relación de Bibliotecas Directorio de Bibliotecas de la Comunidad de Madrid"

## Pruebas realizadas

- Compilación y ejecución de la versión **Java** con `javac`/`java` (JDK 25) ✅
- Compilación y ejecución de la versión **.NET** con `dotnet run` (SDK 10.0.115) ✅
- Consulta real al portal de datos abiertos y extracción de contactos (teléfono, email, dirección) ✅

## Licencia

Los datos consultados pertenecen al portal de datos abiertos de la Comunidad de Madrid y se rigen por sus condiciones de reutilización. Este script se proporciona como utilidad técnica.

<!-- PLATAFORMAS:INICIO -->
## Plataformas: Windows · Android (APK) · Termux y espejo GitHub <-> GitLab

| Plataforma | Versión en este repo | Uso |
|---|---|---|
| Linux | Programa principal del repo (`src/dotnet/DirectorioCM/DirectorioCM.csproj`) | Ejecuta el programa como indica el README principal |
| Windows | `windows/directorio-contactos-comunidad-madrid.cmd` / `windows/directorio-contactos-comunidad-madrid.ps1`, o el proyecto .NET: `src/dotnet/DirectorioCM/DirectorioCM.csproj` | `powershell -ExecutionPolicy Bypass -File windows\directorio-contactos-comunidad-madrid.ps1 --list` · `windows\directorio-contactos-comunidad-madrid.cmd` |
| Android (APK) | `android/directorio-contactos-comunidad-madrid.apk` (WebView + puente a Termux) | Instala el APK y pulsa «Ejecutar en Termux» (requiere Termux de F-Droid) |
| Termux | `termux/directorio-contactos-comunidad-madrid.sh` | `bash termux/directorio-contactos-comunidad-madrid.sh --install` · `bash termux/directorio-contactos-comunidad-madrid.sh --list` · `bash termux/directorio-contactos-comunidad-madrid.sh --run 1` |

- **Espejo bidireccional automático:** GitHub: https://github.com/BENDER35/directorio-contactos-comunidad-madrid · GitLab: https://gitlab.com/BENDER_5000/directorio-contactos-comunidad-madrid
- GitLab → GitHub: *push mirror* nativo de GitLab (Settings → Repository → Mirroring) + respaldo `mirror-pull-gitlab.yml`.
- GitHub → GitLab: workflow `mirror-to-gitlab.yml` + `scripts/mirror.sh --to gitlab` (sin `--force`; si diverge, avisa).
- Verificar sin escribir: `bash scripts/mirror.sh --to gitlab --verify` y `bash scripts/mirror.sh --to github --verify`.
- Detalle completo y comandos de compilación: [`PLATAFORMAS.md`](PLATAFORMAS.md).
<!-- PLATAFORMAS:FIN -->
