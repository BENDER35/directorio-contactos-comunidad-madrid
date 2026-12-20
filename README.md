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

---

## Aviso legal

- **Carácter no oficial:** Este proyecto es una iniciativa ciudadana e informativa, sin vinculación con la administración, organismo o empresa cuyos datos se recopilan. No es un canal oficial de atención ni de tramitación.
- **Veracidad y actualización:** Los datos proceden de fuentes públicas y oficiales cuando así se indica, pero pueden contener errores o quedar desactualizados sin previo aviso. Verifica siempre la información en la fuente oficial antes de cualquier uso oficial o relevante.
- **Datos personales:** Solo se incluyen datos de contacto públicos (cargos, teléfonos de centralita/servicios y webs institucionales). Si eres una persona afectada y quieres solicitar la corrección, actualización o eliminación de tus datos, abre un *issue* en este repositorio o contacta con la persona titular del proyecto. El tratamiento se realiza conforme al Reglamento (UE) 2016/679 (RGPD) y la Ley Orgánica 3/2018 (LOPDGDD).
- **Propiedad intelectual y reutilización:** El código se distribuye bajo la licencia indicada en `LICENSE`, si existe. Los datos y contenidos de terceros pertenecen a sus respectivos titulares y deben reutilizarse respetando las condiciones publicadas por cada fuente (por ejemplo, términos de *open data* o licencia ODbL cuando proceda).
- **Responsabilidad:** La persona autora no responde del uso que se haga de la información ni de los daños derivados de decisiones tomadas basándose en ella, ni de los contenidos de los sitios enlazados. El uso de este proyecto implica aceptar este aviso.
- **Emergencias y envío de currículums:** No utilices los teléfonos, correos electrónicos ni direcciones de este directorio para casos de emergencia ni para enviar tu currículum al departamento de recursos humanos de ningún organismo o empresa. En caso de emergencia llama al 112 o contacta directamente con el servicio oficial correspondiente, y para enviar tu currículum utiliza únicamente los canales oficiales de empleo de cada organismo o empresa. Este proyecto es solo un directorio informativo y no es un canal oficial de atención, tramitación ni selección de personal.

<!-- email-linkedin-v1.1.0 -->
## Búsqueda por correo y LinkedIn (v1.1.0, 2026-12-13)

Todas las bases de datos de esta serie aceptan búsqueda por correo electrónico y por cuenta de LinkedIn. Herramienta común sin dependencias:

```bash
python3 buscar_contactos.py --email texto
python3 buscar_contactos.py --linkedin empresa
python3 buscar_contactos.py --con-email
python3 buscar_contactos.py --con-linkedin
```

La columna `email_verificacion` indica el estado de cada correo (`ok_mx`, `sintaxis_ok_sin_mx`, `sintaxis_invalida`, `sin_correo_publicado`) y la columna `linkedin` contiene la página corporativa verificada cuando existe. Detalle por repositorio: `VERIFICACION_EMAIL_LINKEDIN_2026-12-13.md`.

---

## Versión para Linux de bajos recursos / equipos antiguos (release aparte)

Se publica una release separada **`v2026.12.20-lowres`** pensada para equipos con pocos recursos o hardware antiguo.

### Artefactos (según el proyecto)
- `*-linux-portable.zip` / `.tar.gz`: paquete portable para Linux (scripts/JAR/binarios incluidos cuando aplica).
- `*_all.deb` / `*_amd64.deb`: paquete Debian/Ubuntu.
- `*-windows-x64.zip`: ejecutable/paquete para Windows x64 (cuando aplica).
- `*-linux-x64.zip`, `*-linux-arm64.zip`, `*-linux-armhf.zip`: binarios Linux (cuando aplica).
- `*.jar`: ejecutable Java (requiere JRE 8+), opción ligera para equipos antiguos.

### Recomendaciones para equipos antiguos / bajos recursos
- Preferir el binario/script/ JAR más simple (menor RAM/CPU).
- En Linux usar `.deb` o el paquete portable `.tar.gz`.
- Evitar modos con historial completo o ejecución paralela masiva; usar opciones de límite cuando existan.
- No requiere GPU ni servicios en segundo plano.
