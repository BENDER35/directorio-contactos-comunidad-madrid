using System.Net;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;

namespace DirectorioCM;

/// <summary>
/// DirectorioCM - Buscador de datos de contacto y personas de referencia
/// en conjuntos de datos abiertos de la Comunidad de Madrid.
///
/// Uso:
///   dotnet run -- [--query biblioteca] [--limit 10] [--format table|csv|json] [--output fichero]
///
/// Fuente de datos: https://datos.comunidad.madrid (portal de datos abiertos, CKAN API)
/// </summary>
internal static class Program
{
    private const string CkanBase = "https://datos.comunidad.madrid/catalogo/api/3/action";
    private const string DefaultQuery = "directorio bibliotecas";
    private const int DefaultLimit = 10;

    private static readonly HttpClient Http = CreateHttp();

    private static HttpClient CreateHttp()
    {
        var handler = new HttpClientHandler
        {
            AutomaticDecompression = DecompressionMethods.All,
            AllowAutoRedirect = true
        };
        var c = new HttpClient(handler) { Timeout = TimeSpan.FromSeconds(40) };
        c.DefaultRequestHeaders.UserAgent.ParseAdd("DirectorioCM/1.0 (+https://datos.comunidad.madrid)");
        c.DefaultRequestHeaders.Accept.ParseAdd("application/json, text/csv, */*");
        return c;
    }

    public static async Task<int> Main(string[] args)
    {
        try
        {
            var opts = ParseArgs(args);
            if (opts.ContainsKey("help") || opts.ContainsKey("h"))
            {
                PrintHelp();
                return 0;
            }

            var query = opts.GetValueOrDefault("query", DefaultQuery);
            var limit = ParseInt(opts.GetValueOrDefault("limit"), DefaultLimit);
            var format = (opts.GetValueOrDefault("format", "table") ?? "table").ToLowerInvariant();
            var output = opts.GetValueOrDefault("output");

            Console.WriteLine("=== Directorio de contactos - Comunidad de Madrid ===");
            Console.WriteLine("Fuente: datos.comunidad.madrid (datos abiertos)");
            Console.WriteLine("Consulta: " + query);
            Console.WriteLine();

            // 1) Buscar datasets
            var searchUrl = $"{CkanBase}/package_search?q={Uri.EscapeDataString(query)}&rows=10";
            var searchJson = await Http.GetStringAsync(searchUrl);
            var datasets = ExtractResultList(searchJson);
            if (datasets.Count == 0)
            {
                Console.WriteLine("No se encontraron conjuntos de datos para la consulta: " + query);
                Console.WriteLine("Sugerencia: prueba con --query \"directorio bibliotecas\" o --query \"directorio centros\".");
                return 0;
            }

            Console.WriteLine("Conjuntos de datos encontrados: " + datasets.Count);

            // 2) Probar datasets en orden, priorizando directorios con datos de contacto
            var contacts = new List<Contact>();
            string usedTitle = "";
            ResourceRef? usedRes = null;
            var fallbackContacts = new List<Contact>();
            string fallbackTitle = "";
            ResourceRef? fallbackRes = null;
            foreach (var ds in OrderDatasets(datasets, query))
            {
                var title = Str(ds["title"]);
                var resources = ds["resources"] as JsonArray ?? new JsonArray();
                var res = PickResource(resources);
                if (res == null) continue;
                try
                {
                    var payload = await Http.GetStringAsync(res.Url);
                    var parsed = res.Format.Equals("json", StringComparison.OrdinalIgnoreCase)
                        ? ParseContactsFromJson(payload)
                        : ParseContactsFromCsv(payload);
                    if (parsed.Count > 0)
                    {
                        if (HasContactDetails(parsed))
                        {
                            contacts = parsed;
                            usedTitle = title;
                            usedRes = res;
                            break;
                        }
                        if (fallbackRes == null)
                        {
                            fallbackContacts = parsed;
                            fallbackTitle = title;
                            fallbackRes = res;
                        }
                    }
                }
                catch
                {
                    // probar siguiente dataset
                }
            }
            if (usedRes == null && fallbackRes != null)
            {
                contacts = fallbackContacts;
                usedTitle = fallbackTitle;
                usedRes = fallbackRes;
            }

            if (contacts.Count == 0 || usedRes == null)
            {
                Console.WriteLine("No se pudieron extraer registros de contacto de los conjuntos encontrados.");
                Console.WriteLine("Sugerencia: prueba con --query \"directorio bibliotecas\" o --query \"oficinas empleo\".");
                return 1;
            }

            Console.WriteLine("Usando: " + usedTitle);
            Console.WriteLine();
            Console.WriteLine($"Recurso: {usedRes.Name} ({usedRes.Format})");
            Console.WriteLine("URL: " + usedRes.Url);
            Console.WriteLine();

            if (limit > 0 && contacts.Count > limit)
                contacts = contacts.Take(limit).ToList();

            Console.WriteLine("Registros mostrados: " + contacts.Count);
            Console.WriteLine();

            var rendered = Render(contacts, format);
            Console.WriteLine(rendered);

            if (!string.IsNullOrWhiteSpace(output))
            {
                await File.WriteAllTextAsync(output, rendered, new UTF8Encoding(false));
                Console.WriteLine();
                Console.WriteLine("Resultado guardado en: " + Path.GetFullPath(output));
            }

            Console.WriteLine();
            Console.WriteLine("Campos extraídos por registro: nombre, telefono, email, direccion, localidad, tipo/persona de referencia (cuando existe).");
            Console.WriteLine("Nota: Los datos provienen de registros públicos del portal de datos abiertos de la Comunidad de Madrid.");
            return 0;
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine("Error: " + ex.Message);
            Console.Error.WriteLine("Comprueba la conexión a Internet y que el portal datos.comunidad.madrid esté accesible.");
            return 2;
        }
    }

    private static void PrintHelp()
    {
        Console.WriteLine("DirectorioCM - Buscador de contactos de la Comunidad de Madrid");
        Console.WriteLine();
        Console.WriteLine("Uso:");
        Console.WriteLine("  DirectorioCM [opciones]              (ejecutable publicado)");
        Console.WriteLine("  dotnet run -- [opciones]             (desde el código fuente)");
        Console.WriteLine();
        Console.WriteLine("Opciones:");
        Console.WriteLine("  --query <texto>    Término de búsqueda en el catálogo (por defecto: biblioteca)");
        Console.WriteLine("  --limit <n>        Número máximo de registros a mostrar (por defecto: 10, 0 = sin límite)");
        Console.WriteLine("  --format <fmt>     Formato de salida: table (defecto), csv, json");
        Console.WriteLine("  --output <fichero> Guarda la salida en un fichero");
        Console.WriteLine("  --help             Muestra esta ayuda");
        Console.WriteLine();
        Console.WriteLine("Ejemplos:");
        Console.WriteLine("  DirectorioCM --query biblioteca --limit 5");
        Console.WriteLine("  DirectorioCM --query bibliobus --format csv --output contactos.csv");
        Console.WriteLine("  DirectorioCM --query \"centro mayores\" --format json");
    }

    // ---------------- Args ----------------
    private static Dictionary<string, string> ParseArgs(string[] args)
    {
        var d = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        for (int i = 0; i < args.Length; i++)
        {
            var a = args[i];
            if (a.StartsWith("--", StringComparison.Ordinal))
            {
                var key = a[2..];
                var val = "true";
                if (i + 1 < args.Length && !args[i + 1].StartsWith("--", StringComparison.Ordinal))
                    val = args[++i];
                d[key] = val;
            }
            else if (a == "-h") d["help"] = "true";
        }
        return d;
    }

    private static int ParseInt(string? s, int def) => int.TryParse(s, out var n) ? n : def;

    // ---------------- CKAN ----------------
    private static List<JsonObject> ExtractResultList(string json)
    {
        var node = JsonNode.Parse(json) as JsonObject;
        var results = node?["result"]?["results"] as JsonArray;
        var list = new List<JsonObject>();
        if (results == null) return list;
        foreach (var item in results)
            if (item is JsonObject o) list.Add(o);
        return list;
    }

    private static string Str(JsonNode? n)
    {
        if (n == null) return "";
        if (n is JsonValue v && v.TryGetValue<string>(out var s)) return s ?? "";
        return n.ToString();
    }

    private sealed record ResourceRef(string Name, string Format, string Url);

    private static ResourceRef? PickResource(JsonArray resources)
    {
        ResourceRef? jsonRes = null;
        ResourceRef? csvRes = null;
        foreach (var item in resources)
        {
            if (item is not JsonObject r) continue;
            var fmt = Str(r["format"]).Trim().ToLowerInvariant();
            var url = Str(r["url"]).Trim();
            var name = Str(r["name"]).Trim();
            if (string.IsNullOrEmpty(url)) continue;
            if (fmt == "json" && jsonRes == null) jsonRes = new ResourceRef(name, "json", url);
            if (fmt == "csv" && csvRes == null) csvRes = new ResourceRef(name, "csv", url);
        }
        return jsonRes ?? csvRes;
    }


    private static List<JsonObject> OrderDatasets(List<JsonObject> datasets, string query)
    {
        var q = query.ToLowerInvariant();
        return datasets
            .OrderByDescending(ds => ScoreDataset(ds, q))
            .ToList();
    }

    private static int ScoreDataset(JsonObject ds, string q)
    {
        var title = Str(ds["title"]).ToLowerInvariant();
        var name = Str(ds["name"]).ToLowerInvariant();
        int score = 0;
        if (title.Contains("directorio")) score += 50;
        if (name.Contains("directorio")) score += 50;
        if (title.Contains("contacto")) score += 20;
        if (title.Contains("telefono") || title.Contains("teléfono")) score += 15;
        foreach (var token in q.Split(' ', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
        {
            if (token.Length < 3) continue;
            if (title.Contains(token)) score += 5;
        }
        var resources = ds["resources"] as JsonArray ?? new JsonArray();
        foreach (var item in resources)
        {
            if (item is not JsonObject r) continue;
            var fmt = Str(r["format"]).ToLowerInvariant();
            if (fmt == "json") score += 3;
            if (fmt == "csv") score += 1;
        }
        return score;
    }

    private static bool HasContactDetails(List<Contact> contacts)
    {
        int withPhone = 0, withEmail = 0;
        int sample = Math.Min(contacts.Count, 10);
        for (int i = 0; i < sample; i++)
        {
            var c = contacts[i];
            if (!string.IsNullOrWhiteSpace(c.Telefono)) withPhone++;
            if (!string.IsNullOrWhiteSpace(c.Email)) withEmail++;
        }
        return withPhone > 0 || withEmail > 0;
    }
    // ---------------- Contact model ----------------
    private sealed class Contact
    {
        public string Nombre { get; set; } = "";
        public string Telefono { get; set; } = "";
        public string Email { get; set; } = "";
        public string Direccion { get; set; } = "";
        public string Localidad { get; set; } = "";
        public string CodigoPostal { get; set; } = "";
        public string Tipo { get; set; } = "";
        public string Horario { get; set; } = "";

        public Dictionary<string, string> ToMap() => new()
        {
            ["nombre"] = Nombre,
            ["telefono"] = Telefono,
            ["email"] = Email,
            ["direccion"] = Direccion,
            ["localidad"] = Localidad,
            ["codigo_postal"] = CodigoPostal,
            ["tipo_referencia"] = Tipo,
            ["horario"] = Horario
        };
    }

    // ---------------- JSON contacts ----------------
    private static List<Contact> ParseContactsFromJson(string json)
    {
        var node = JsonNode.Parse(json);
        var rows = new List<JsonObject>();
        if (node is JsonArray arr)
        {
            foreach (var item in arr) if (item is JsonObject o) rows.Add(o);
        }
        else if (node is JsonObject obj)
        {
            if (obj["data"] is JsonArray data)
                foreach (var item in data) if (item is JsonObject o) rows.Add(o);
            if (rows.Count == 0)
            {
                foreach (var kv in obj)
                {
                    if (kv.Value is JsonArray a)
                    {
                        foreach (var item in a) if (item is JsonObject o) rows.Add(o);
                        if (rows.Count > 0) break;
                    }
                }
            }
        }

        var outList = new List<Contact>();
        foreach (var row in rows)
        {
            var c = ContactFromRow(row);
            if (!IsEmpty(c)) outList.Add(c);
        }
        return outList;
    }

    private static Contact ContactFromRow(JsonObject row)
    {
        var c = new Contact
        {
            Nombre = First(row, "nombre_biblioteca", "nombre", "denominacion", "centro", "organismo", "razon_social", "title", "name"),
            Telefono = NormalizePhone(First(row, "telefono", "teléfono", "phone", "telefono1", "telefono_contacto")),
            Email = NormalizeEmail(First(row, "mail", "email", "correo", "correo_electronico", "e-mail", "contacto_email")),
            Direccion = First(row, "direccion", "dirección", "address", "domicilio", "via"),
            Localidad = First(row, "localidad", "municipio", "poblacion", "ciudad"),
            CodigoPostal = First(row, "codigo_postal", "cp", "cod_postal"),
            Tipo = First(row, "tipo_biblioteca", "tipo", "categoria", "titularidad", "dependencia", "persona_referencia", "responsable"),
            Horario = First(row, "horario", "horario_atencion", "horarios")
        };
        return c;
    }

    private static string First(JsonObject row, params string[] keys)
    {
        foreach (var k in keys)
        {
            if (row[k] is JsonNode n)
            {
                var v = Str(n).Trim();
                if (!string.IsNullOrEmpty(v) && !v.Equals("null", StringComparison.OrdinalIgnoreCase)) return v;
            }
        }
        // normalized lookup
        var norm = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        foreach (var kv in row) norm[NormalizeKey(kv.Key)] = kv.Key;
        foreach (var k in keys)
        {
            var nk = NormalizeKey(k);
            if (norm.TryGetValue(nk, out var real) && row[real] is JsonNode n)
            {
                var v = Str(n).Trim();
                if (!string.IsNullOrEmpty(v) && !v.Equals("null", StringComparison.OrdinalIgnoreCase)) return v;
            }
        }
        return "";
    }

    private static string NormalizeKey(string k)
    {
        var s = k.ToLowerInvariant().Trim();
        s = s.Replace('á', 'a').Replace('é', 'e').Replace('í', 'i').Replace('ó', 'o').Replace('ú', 'u').Replace('ñ', 'n');
        var sb = new StringBuilder(s.Length);
        foreach (var ch in s) sb.Append(char.IsLetterOrDigit(ch) ? ch : '_');
        return sb.ToString();
    }

    private static string NormalizePhone(string p)
    {
        if (string.IsNullOrWhiteSpace(p)) return "";
        var s = string.Join(' ', p.Split((char[]?)null, StringSplitOptions.RemoveEmptyEntries));
        var digits = new string(s.Where(char.IsDigit).ToArray());
        if (digits.Length == 16 && s.All(char.IsDigit)) return digits[..9] + " / " + digits[9..];
        if (digits.Length == 18 && s.All(char.IsDigit)) return digits[..9] + " / " + digits[9..];
        return s;
    }

    private static string NormalizeEmail(string e) => string.IsNullOrWhiteSpace(e) ? "" : e.Trim().Replace(" ", "");
    private static bool IsEmpty(Contact c) => string.IsNullOrEmpty(c.Nombre) && string.IsNullOrEmpty(c.Telefono) && string.IsNullOrEmpty(c.Email) && string.IsNullOrEmpty(c.Direccion);

    // ---------------- CSV ----------------
    private static List<Contact> ParseContactsFromCsv(string csv)
    {
        var rows = ParseCsv(csv);
        var list = new List<Contact>();
        if (rows.Count == 0) return list;
        var header = rows[0];
        var idx = new Dictionary<string, int>(StringComparer.OrdinalIgnoreCase);
        for (int i = 0; i < header.Length; i++) idx[NormalizeKey(header[i])] = i;

        for (int r = 1; r < rows.Count; r++)
        {
            var row = rows[r];
            var c = new Contact
            {
                Nombre = GetCsv(row, idx, "nombre_biblioteca", "nombre", "denominacion", "centro", "organismo", "razon_social"),
                Telefono = NormalizePhone(GetCsv(row, idx, "telefono", "phone", "telefono1", "telefono_contacto")),
                Email = NormalizeEmail(GetCsv(row, idx, "mail", "email", "correo", "correo_electronico")),
                Direccion = GetCsv(row, idx, "direccion", "domicilio", "via"),
                Localidad = GetCsv(row, idx, "localidad", "municipio", "poblacion"),
                CodigoPostal = GetCsv(row, idx, "codigo_postal", "cp"),
                Tipo = GetCsv(row, idx, "tipo_biblioteca", "tipo", "categoria", "titularidad", "persona_referencia", "responsable"),
                Horario = GetCsv(row, idx, "horario", "horarios")
            };
            if (!IsEmpty(c)) list.Add(c);
        }
        return list;
    }

    private static string GetCsv(string[] row, Dictionary<string, int> idx, params string[] keys)
    {
        foreach (var k in keys)
        {
            if (idx.TryGetValue(NormalizeKey(k), out var i) && i >= 0 && i < row.Length)
            {
                var v = row[i].Trim();
                if (!string.IsNullOrEmpty(v) && !v.Equals("null", StringComparison.OrdinalIgnoreCase)) return v;
            }
        }
        return "";
    }

    private static List<string[]> ParseCsv(string csv)
    {
        var result = new List<string[]>();
        var row = new List<string>();
        var cur = new StringBuilder();
        bool inQuotes = false;
        char delim = DetectDelimiter(csv);
        for (int i = 0; i < csv.Length; i++)
        {
            char ch = csv[i];
            if (inQuotes)
            {
                if (ch == '"')
                {
                    if (i + 1 < csv.Length && csv[i + 1] == '"') { cur.Append('"'); i++; }
                    else inQuotes = false;
                }
                else cur.Append(ch);
            }
            else
            {
                if (ch == '"') inQuotes = true;
                else if (ch == delim) { row.Add(cur.ToString()); cur.Clear(); }
                else if (ch == '\n' || ch == '\r')
                {
                    if (ch == '\r' && i + 1 < csv.Length && csv[i + 1] == '\n') i++;
                    row.Add(cur.ToString()); cur.Clear();
                    if (!(row.Count == 1 && row[0].Length == 0)) result.Add(row.ToArray());
                    row = new List<string>();
                }
                else cur.Append(ch);
            }
        }
        if (cur.Length > 0 || row.Count > 0) { row.Add(cur.ToString()); result.Add(row.ToArray()); }
        return result;
    }

    private static char DetectDelimiter(string csv)
    {
        int comma = 0, semi = 0;
        for (int i = 0; i < csv.Length && i < 5000; i++)
        {
            var c = csv[i];
            if (c == '\n') break;
            if (c == ',') comma++;
            if (c == ';') semi++;
        }
        return semi > comma ? ';' : ',';
    }

    // ---------------- Rendering ----------------
    private static string Render(List<Contact> contacts, string format) => format switch
    {
        "json" => RenderJson(contacts),
        "csv" => RenderCsv(contacts),
        _ => RenderTable(contacts)
    };

    private static string RenderTable(List<Contact> contacts)
    {
        string[] cols = { "nombre", "telefono", "email", "direccion", "localidad", "tipo_referencia" };
        var widths = cols.Select(c => c.Length).ToArray();
        var rows = new List<string[]>();
        foreach (var c in contacts)
        {
            var m = c.ToMap();
            var r = new string[cols.Length];
            for (int i = 0; i < cols.Length; i++)
            {
                r[i] = Safe(m.GetValueOrDefault(cols[i]) ?? "");
                if (r[i].Length > widths[i]) widths[i] = Math.Min(r[i].Length, 42);
                if (r[i].Length > 42) r[i] = r[i][..39] + "...";
            }
            rows.Add(r);
        }
        var sb = new StringBuilder();
        for (int i = 0; i < cols.Length; i++) { if (i > 0) sb.Append(" | "); sb.Append(Pad(cols[i], widths[i])); }
        sb.AppendLine();
        for (int i = 0; i < cols.Length; i++) { if (i > 0) sb.Append("-+-"); sb.Append(new string('-', widths[i])); }
        sb.AppendLine();
        foreach (var r in rows)
        {
            for (int i = 0; i < cols.Length; i++) { if (i > 0) sb.Append(" | "); sb.Append(Pad(r[i], widths[i])); }
            sb.AppendLine();
        }
        return sb.ToString();
    }

    private static string Pad(string s, int w) => s.Length >= w ? s : s + new string(' ', w - s.Length);
    private static string Safe(string s) => (s ?? "").Replace("\n", " ").Replace("\r", " ").Trim();

    private static string RenderCsv(List<Contact> contacts)
    {
        string[] cols = { "nombre", "telefono", "email", "direccion", "localidad", "codigo_postal", "tipo_referencia", "horario" };
        var sb = new StringBuilder();
        sb.AppendLine(string.Join(",", cols));
        foreach (var c in contacts)
        {
            var m = c.ToMap();
            sb.AppendLine(string.Join(",", cols.Select(col => CsvEscape(m.GetValueOrDefault(col) ?? ""))));
        }
        return sb.ToString();
    }

    private static string CsvEscape(string s)
    {
        if (s == null) return "";
        bool need = s.Contains(',') || s.Contains('"') || s.Contains('\n') || s.Contains('\r');
        var v = s.Replace("\"", "\"\"");
        return need ? "\"" + v + "\"" : v;
    }

    private static string RenderJson(List<Contact> contacts)
    {
        var arr = new JsonArray();
        foreach (var c in contacts)
        {
            var obj = new JsonObject();
            foreach (var kv in c.ToMap()) obj[kv.Key] = kv.Value;
            arr.Add(obj);
        }
        return JsonSerializer.Serialize(arr, new JsonSerializerOptions { WriteIndented = true }) + Environment.NewLine;
    }
}
