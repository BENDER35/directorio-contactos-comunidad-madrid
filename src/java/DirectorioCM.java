import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DirectorioCM - Buscador de datos de contacto y personas de referencia
 * en conjuntos de datos abiertos de la Comunidad de Madrid.
 *
 * Uso:
 *   java DirectorioCM [--query biblioteca] [--limit 10] [--format table|csv|json] [--output fichero]
 *
 * Fuente de datos: https://datos.comunidad.madrid (portal de datos abiertos, CKAN API)
 */
public class DirectorioCM {

    static final String CKAN_BASE = "https://datos.comunidad.madrid/catalogo/api/3/action";
    static final String DEFAULT_QUERY = "directorio bibliotecas";
    static final int DEFAULT_LIMIT = 10;

    static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    public static void main(String[] args) throws Exception {
        Map<String, String> opts = parseArgs(args);
        if (opts.containsKey("help") || opts.containsKey("h")) {
            printHelp();
            return;
        }

        String query = opts.getOrDefault("query", DEFAULT_QUERY);
        int limit = parseInt(opts.get("limit"), DEFAULT_LIMIT);
        String format = opts.getOrDefault("format", "table").toLowerCase(Locale.ROOT);
        String output = opts.get("output");

        System.out.println("=== Directorio de contactos - Comunidad de Madrid ===");
        System.out.println("Fuente: datos.comunidad.madrid (datos abiertos)");
        System.out.println("Consulta: " + query);
        System.out.println();

        // 1) Buscar datasets
        String searchUrl = CKAN_BASE + "/package_search?q=" + enc(query) + "&rows=10";
        String searchJson = httpGet(searchUrl);
        List<Map<String, Object>> datasets = extractResultList(searchJson);
        if (datasets.isEmpty()) {
            System.out.println("No se encontraron conjuntos de datos para la consulta: " + query);
            System.out.println("Sugerencia: prueba con --query \"directorio bibliotecas\", --query \"directorio centros\"");
            return;
        }

        System.out.println("Conjuntos de datos encontrados: " + datasets.size());

        // 2) Probar datasets en orden, priorizando los que parezcan directorios con datos de contacto
        List<Contact> contacts = new ArrayList<>();
        String usedTitle = "";
        ResourceRef usedRes = null;
        List<Contact> fallbackContacts = new ArrayList<>();
        String fallbackTitle = "";
        ResourceRef fallbackRes = null;
        List<Map<String, Object>> ordered = orderDatasets(datasets, query);
        for (Map<String, Object> ds : ordered) {
            String title = str(ds.get("title"));
            List<Map<String, Object>> resources = asListOfMaps(ds.get("resources"));
            ResourceRef res = pickResource(resources);
            if (res == null) continue;
            try {
                String payload = httpGet(res.url);
                List<Contact> parsed = "json".equalsIgnoreCase(res.format)
                        ? parseContactsFromJson(payload)
                        : parseContactsFromCsv(payload);
                if (!parsed.isEmpty()) {
                    if (hasContactDetails(parsed)) {
                        contacts = parsed;
                        usedTitle = title;
                        usedRes = res;
                        break; // good enough
                    }
                    if (fallbackRes == null) {
                        fallbackContacts = parsed;
                        fallbackTitle = title;
                        fallbackRes = res;
                    }
                }
            } catch (Exception ex) {
                // probar siguiente dataset
            }
        }
        if (usedRes == null && fallbackRes != null) {
            contacts = fallbackContacts;
            usedTitle = fallbackTitle;
            usedRes = fallbackRes;
        }

        if (contacts.isEmpty() || usedRes == null) {
            System.out.println("No se pudieron extraer registros de contacto de los conjuntos encontrados.");
            System.out.println("Sugerencia: prueba con --query \"directorio bibliotecas\" o --query \"oficinas empleo\".");
            return;
        }

        System.out.println("Usando: " + usedTitle);
        System.out.println();
        System.out.println("Recurso: " + usedRes.name + " (" + usedRes.format + ")");
        System.out.println("URL: " + usedRes.url);
        System.out.println();

        // Limitar
        if (limit > 0 && contacts.size() > limit) {
            contacts = new ArrayList<>(contacts.subList(0, limit));
        }

        System.out.println("Registros mostrados: " + contacts.size());
        System.out.println();

        String rendered = render(contacts, format);
        System.out.println(rendered);

        if (output != null && !output.isBlank()) {
            Files.writeString(Path.of(output), rendered, StandardCharsets.UTF_8);
            System.out.println();
            System.out.println("Resultado guardado en: " + Path.of(output).toAbsolutePath());
        }

        // Resumen de campos de contacto
        System.out.println();
        System.out.println("Campos extraídos por registro: nombre, telefono, email, direccion, localidad, tipo/persona de referencia (cuando existe).");
        System.out.println("Nota: Los datos provienen de registros públicos del portal de datos abiertos de la Comunidad de Madrid.");
    }

    static void printHelp() {
        System.out.println("DirectorioCM - Buscador de contactos de la Comunidad de Madrid");
        System.out.println();
        System.out.println("Uso:");
        System.out.println("  java DirectorioCM [opciones]");
        System.out.println();
        System.out.println("Opciones:");
        System.out.println("  --query <texto>    Término de búsqueda en el catálogo (por defecto: biblioteca)");
        System.out.println("  --limit <n>        Número máximo de registros a mostrar (por defecto: 10, 0 = sin límite)");
        System.out.println("  --format <fmt>     Formato de salida: table (defecto), csv, json");
        System.out.println("  --output <fichero> Guarda la salida en un fichero");
        System.out.println("  --help             Muestra esta ayuda");
        System.out.println();
        System.out.println("Ejemplos:");
        System.out.println("  java DirectorioCM --query biblioteca --limit 5");
        System.out.println("  java DirectorioCM --query bibliobus --format csv --output contactos.csv");
        System.out.println("  java DirectorioCM --query \"centro mayores\" --format json");
    }

    // ---------------- HTTP ----------------
    static String httpGet(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(40))
                .header("User-Agent", "DirectorioCM/1.0 (+https://datos.comunidad.madrid)")
                .header("Accept", "application/json, text/csv, */*")
                .GET()
                .build();
        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
            return resp.body();
        }
        throw new IOException("HTTP " + resp.statusCode() + " al obtener: " + url);
    }

    static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    // ---------------- Argument parsing ----------------
    static Map<String, String> parseArgs(String[] args) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (a.startsWith("--")) {
                String key = a.substring(2);
                String val = "true";
                if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                    val = args[++i];
                }
                out.put(key, val);
            } else if (a.equals("-h")) {
                out.put("help", "true");
            }
        }
        return out;
    }

    static int parseInt(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    // ---------------- CKAN JSON parsing (minimal, no external deps) ----------------
    static List<Map<String, Object>> extractResultList(String json) {
        // Navigate to result.results[]
        Object root = MiniJson.parse(json);
        if (!(root instanceof Map)) return List.of();
        Object result = ((Map<?, ?>) root).get("result");
        if (!(result instanceof Map)) return List.of();
        Object results = ((Map<?, ?>) result).get("results");
        return asListOfMaps(results);
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> asListOfMaps(Object o) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (o instanceof List) {
            for (Object item : (List<?>) o) {
                if (item instanceof Map) out.add((Map<String, Object>) item);
            }
        }
        return out;
    }

    static String str(Object o) { return o == null ? "" : String.valueOf(o); }


    static List<Map<String, Object>> orderDatasets(List<Map<String, Object>> datasets, String query) {
        List<Map<String, Object>> out = new ArrayList<>(datasets);
        String q = query.toLowerCase(Locale.ROOT);
        out.sort((a, b) -> Integer.compare(scoreDataset(b, q), scoreDataset(a, q)));
        return out;
    }

    static int scoreDataset(Map<String, Object> ds, String q) {
        String title = str(ds.get("title")).toLowerCase(Locale.ROOT);
        String name = str(ds.get("name")).toLowerCase(Locale.ROOT);
        int score = 0;
        if (title.contains("directorio")) score += 50;
        if (name.contains("directorio")) score += 50;
        if (title.contains("contacto")) score += 20;
        if (title.contains("telefono") || title.contains("teléfono")) score += 15;
        for (String token : q.split("\\\\s+")) {
            if (token.length() < 3) continue;
            if (title.contains(token)) score += 5;
        }
        // prefer datasets with json resources
        List<Map<String, Object>> resources = asListOfMaps(ds.get("resources"));
        for (Map<String, Object> r : resources) {
            String fmt = str(r.get("format")).toLowerCase(Locale.ROOT);
            if (fmt.equals("json")) score += 3;
            if (fmt.equals("csv")) score += 1;
        }
        return score;
    }

    static boolean hasContactDetails(List<Contact> contacts) {
        int withPhone = 0, withEmail = 0;
        int sample = Math.min(contacts.size(), 10);
        for (int i = 0; i < sample; i++) {
            Contact c = contacts.get(i);
            if (c.telefono != null && !c.telefono.isBlank()) withPhone++;
            if (c.email != null && !c.email.isBlank()) withEmail++;
        }
        return withPhone > 0 || withEmail > 0;
    }
    // ---------------- Resource selection ----------------
    static class ResourceRef {
        String name; String format; String url;
        ResourceRef(String name, String format, String url) { this.name = name; this.format = format; this.url = url; }
    }

    static ResourceRef pickResource(List<Map<String, Object>> resources) {
        ResourceRef jsonRes = null;
        ResourceRef csvRes = null;
        for (Map<String, Object> r : resources) {
            String fmt = str(r.get("format")).trim().toLowerCase(Locale.ROOT);
            String url = str(r.get("url")).trim();
            String name = str(r.get("name")).trim();
            if (url.isEmpty()) continue;
            if (fmt.equals("json") && jsonRes == null) jsonRes = new ResourceRef(name, "json", url);
            if (fmt.equals("csv") && csvRes == null) csvRes = new ResourceRef(name, "csv", url);
        }
        return jsonRes != null ? jsonRes : csvRes;
    }

    // ---------------- Contact model ----------------
    static class Contact {
        String nombre = "";
        String telefono = "";
        String email = "";
        String direccion = "";
        String localidad = "";
        String codigoPostal = "";
        String tipo = "";       // tipo / categoría / persona de referencia
        String horario = "";

        Map<String, String> toMap() {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("nombre", nombre);
            m.put("telefono", telefono);
            m.put("email", email);
            m.put("direccion", direccion);
            m.put("localidad", localidad);
            m.put("codigo_postal", codigoPostal);
            m.put("tipo_referencia", tipo);
            m.put("horario", horario);
            return m;
        }
    }

    // ---------------- JSON contacts parsing ----------------
    static List<Contact> parseContactsFromJson(String json) {
        Object root = MiniJson.parse(json);
        List<Map<String, Object>> rows = new ArrayList<>();
        if (root instanceof List) {
            rows = asListOfMaps(root);
        } else if (root instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) root;
            // common shapes: {data:[...]}, {result:{records:[...]}} etc.
            Object data = m.get("data");
            if (data instanceof List) rows = asListOfMaps(data);
            if (rows.isEmpty()) {
                for (Object v : m.values()) {
                    if (v instanceof List) { rows = asListOfMaps(v); if (!rows.isEmpty()) break; }
                }
            }
        }
        List<Contact> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Contact c = contactFromRow(row);
            if (!isEmptyContact(c)) out.add(c);
        }
        return out;
    }

    static Contact contactFromRow(Map<String, Object> row) {
        Contact c = new Contact();
        c.nombre = first(row, "nombre_biblioteca", "nombre", "denominacion", "centro", "organismo", "razon_social", "title", "name");
        c.telefono = first(row, "telefono", "teléfono", "phone", "telefono1", "telefono_contacto");
        c.email = first(row, "mail", "email", "correo", "correo_electronico", "e-mail", "contacto_email");
        c.direccion = first(row, "direccion", "dirección", "address", "domicilio", "via");
        c.localidad = first(row, "localidad", "municipio", "poblacion", "ciudad");
        c.codigoPostal = first(row, "codigo_postal", "cp", "cod_postal");
        c.tipo = first(row, "tipo_biblioteca", "tipo", "categoria", "titularidad", "dependencia", "persona_referencia", "responsable");
        c.horario = first(row, "horario", "horario_atencion", "horarios");
        // normalize phone/email (sometimes multiple numbers concatenated)
        c.telefono = normalizePhone(c.telefono);
        c.email = normalizeEmail(c.email);
        return c;
    }

    static String first(Map<String, Object> row, String... keys) {
        // direct match
        for (String k : keys) {
            if (row.containsKey(k) && row.get(k) != null) {
                String v = String.valueOf(row.get(k)).trim();
                if (!v.isEmpty() && !"null".equalsIgnoreCase(v)) return v;
            }
        }
        // case-insensitive / normalized match
        Map<String, String> norm = new HashMap<>();
        for (String k : row.keySet()) norm.put(normalizeKey(k), k);
        for (String k : keys) {
            String real = norm.get(normalizeKey(k));
            if (real != null && row.get(real) != null) {
                String v = String.valueOf(row.get(real)).trim();
                if (!v.isEmpty() && !"null".equalsIgnoreCase(v)) return v;
            }
        }
        return "";
    }

    static String normalizeKey(String k) {
        String s = k.toLowerCase(Locale.ROOT).trim();
        s = s.replace('á','a').replace('é','e').replace('í','i').replace('ó','o').replace('ú','u').replace('ñ','n');
        s = s.replaceAll("[^a-z0-9]+", "_");
        return s;
    }

    static String normalizePhone(String p) {
        if (p == null) return "";
        String s = p.replaceAll("\\s+", " ").trim();
        // split concatenated numbers like 9172885091728860 -> 917288509 / 91728860 heuristic
        String digits = s.replaceAll("[^0-9]", "");
        if (digits.length() == 16 && s.matches("\\d{16}")) {
            return digits.substring(0, 9) + " / " + digits.substring(9);
        }
        if (digits.length() == 18 && s.matches("\\d{18}")) {
            return digits.substring(0, 9) + " / " + digits.substring(9);
        }
        return s;
    }

    static String normalizeEmail(String e) {
        if (e == null) return "";
        return e.trim().replace(" ", "");
    }

    static boolean isEmptyContact(Contact c) {
        return c.nombre.isEmpty() && c.telefono.isEmpty() && c.email.isEmpty() && c.direccion.isEmpty();
    }

    // ---------------- CSV parsing ----------------
    static List<Contact> parseContactsFromCsv(String csv) {
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty()) return List.of();
        String[] header = rows.get(0);
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < header.length; i++) idx.put(normalizeKey(header[i]), i);

        List<Contact> out = new ArrayList<>();
        for (int r = 1; r < rows.size(); r++) {
            String[] row = rows.get(r);
            Contact c = new Contact();
            c.nombre = getCsv(row, idx, "nombre_biblioteca", "nombre", "denominacion", "centro", "organismo", "razon_social");
            c.telefono = normalizePhone(getCsv(row, idx, "telefono", "phone", "telefono1", "telefono_contacto"));
            c.email = normalizeEmail(getCsv(row, idx, "mail", "email", "correo", "correo_electronico"));
            c.direccion = getCsv(row, idx, "direccion", "domicilio", "via");
            c.localidad = getCsv(row, idx, "localidad", "municipio", "poblacion");
            c.codigoPostal = getCsv(row, idx, "codigo_postal", "cp");
            c.tipo = getCsv(row, idx, "tipo_biblioteca", "tipo", "categoria", "titularidad", "persona_referencia", "responsable");
            c.horario = getCsv(row, idx, "horario", "horarios");
            if (!isEmptyContact(c)) out.add(c);
        }
        return out;
    }

    static String getCsv(String[] row, Map<String, Integer> idx, String... keys) {
        for (String k : keys) {
            Integer i = idx.get(normalizeKey(k));
            if (i != null && i >= 0 && i < row.length) {
                String v = row[i].trim();
                if (!v.isEmpty() && !"null".equalsIgnoreCase(v)) return v;
            }
        }
        return "";
    }

    static List<String[]> parseCsv(String csv) {
        // basic RFC4180 parser
        List<String[]> out = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        // detect delimiter (comma or semicolon) from first line
        char delim = detectDelimiter(csv);
        for (int i = 0; i < csv.length(); i++) {
            char ch = csv.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else { inQuotes = false; }
                } else {
                    cur.append(ch);
                }
            } else {
                if (ch == '"') { inQuotes = true; }
                else if (ch == delim) { row.add(cur.toString()); cur.setLength(0); }
                else if (ch == '\n' || ch == '\r') {
                    if (ch == '\r' && i + 1 < csv.length() && csv.charAt(i + 1) == '\n') i++;
                    row.add(cur.toString()); cur.setLength(0);
                    if (!(row.size() == 1 && row.get(0).isEmpty())) out.add(row.toArray(new String[0]));
                    row = new ArrayList<>();
                } else {
                    cur.append(ch);
                }
            }
        }
        if (cur.length() > 0 || !row.isEmpty()) { row.add(cur.toString()); out.add(row.toArray(new String[0])); }
        return out;
    }

    static char detectDelimiter(String csv) {
        int comma = 0, semi = 0;
        for (int i = 0; i < csv.length() && i < 5000; i++) {
            char c = csv.charAt(i);
            if (c == '\n') break;
            if (c == ',') comma++;
            if (c == ';') semi++;
        }
        return semi > comma ? ';' : ',';
    }

    // ---------------- Rendering ----------------
    static String render(List<Contact> contacts, String format) {
        switch (format) {
            case "json": return renderJson(contacts);
            case "csv": return renderCsv(contacts);
            default: return renderTable(contacts);
        }
    }

    static String renderTable(List<Contact> contacts) {
        String[] cols = {"nombre", "telefono", "email", "direccion", "localidad", "tipo_referencia"};
        int[] widths = new int[cols.length];
        for (int i = 0; i < cols.length; i++) widths[i] = cols[i].length();
        List<String[]> rows = new ArrayList<>();
        for (Contact c : contacts) {
            Map<String, String> m = c.toMap();
            String[] r = new String[cols.length];
            for (int i = 0; i < cols.length; i++) {
                r[i] = safe(m.get(cols[i]));
                if (r[i].length() > widths[i]) widths[i] = Math.min(r[i].length(), 42);
                if (r[i].length() > 42) r[i] = r[i].substring(0, 39) + "...";
            }
            rows.add(r);
        }
        StringBuilder sb = new StringBuilder();
        // header
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) sb.append(" | ");
            sb.append(pad(cols[i], widths[i]));
        }
        sb.append("\n");
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) sb.append("-+-");
            sb.append("-".repeat(widths[i]));
        }
        sb.append("\n");
        for (String[] r : rows) {
            for (int i = 0; i < cols.length; i++) {
                if (i > 0) sb.append(" | ");
                sb.append(pad(r[i], widths[i]));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    static String pad(String s, int w) {
        if (s.length() >= w) return s;
        return s + " ".repeat(w - s.length());
    }

    static String safe(String s) { return s == null ? "" : s.replace("\n", " ").replace("\r", " ").trim(); }

    static String renderCsv(List<Contact> contacts) {
        String[] cols = {"nombre", "telefono", "email", "direccion", "localidad", "codigo_postal", "tipo_referencia", "horario"};
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", cols)).append("\n");
        for (Contact c : contacts) {
            Map<String, String> m = c.toMap();
            for (int i = 0; i < cols.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(csvEscape(m.get(cols[i])));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    static String csvEscape(String s) {
        if (s == null) return "";
        boolean need = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        String v = s.replace("\"", "\"\"");
        return need ? "\"" + v + "\"" : v;
    }

    static String renderJson(List<Contact> contacts) {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < contacts.size(); i++) {
            Map<String, String> m = contacts.get(i).toMap();
            sb.append("  {");
            int j = 0;
            for (Map.Entry<String, String> e : m.entrySet()) {
                if (j++ > 0) sb.append(", ");
                sb.append(jsonStr(e.getKey())).append(": ").append(jsonStr(e.getValue()));
            }
            sb.append("}");
            if (i + 1 < contacts.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        return sb.toString();
    }

    static String jsonStr(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int)c));
                    else sb.append(c);
            }
        }
        sb.append("\"");
        return sb.toString();
    }
}

/**
 * Minimal JSON parser (objects, arrays, strings, numbers, booleans, null).
 * Avoids external dependencies so the script can be compiled with plain javac.
 */
class MiniJson {
    private final String s;
    private int i;

    private MiniJson(String s) { this.s = s; this.i = 0; }

    static Object parse(String s) {
        try {
            MiniJson p = new MiniJson(s);
            Object v = p.readValue();
            return v;
        } catch (Exception e) {
            throw new RuntimeException("Error parseando JSON: " + e.getMessage(), e);
        }
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    private Object readValue() {
        ws();
        if (i >= s.length()) throw err("fin inesperado");
        char c = s.charAt(i);
        if (c == '{') return readObject();
        if (c == '[') return readArray();
        if (c == '"') return readString();
        if (c == 't' || c == 'f') return readBool();
        if (c == 'n') return readNull();
        if (c == '-' || (c >= '0' && c <= '9')) return readNumber();
        throw err("valor inesperado '" + c + "'");
    }

    private Map<String, Object> readObject() {
        Map<String, Object> m = new LinkedHashMap<>();
        expect('{');
        ws();
        if (peek('}')) { i++; return m; }
        while (true) {
            ws();
            String key = readString();
            ws();
            expect(':');
            Object val = readValue();
            m.put(key, val);
            ws();
            if (peek('}')) { i++; break; }
            expect(',');
        }
        return m;
    }

    private List<Object> readArray() {
        List<Object> a = new ArrayList<>();
        expect('[');
        ws();
        if (peek(']')) { i++; return a; }
        while (true) {
            Object v = readValue();
            a.add(v);
            ws();
            if (peek(']')) { i++; break; }
            expect(',');
        }
        return a;
    }

    private String readString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                if (i >= s.length()) throw err("escape incompleto");
                char e = s.charAt(i++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw err("unicode incompleto");
                        int cp = Integer.parseInt(s.substring(i, i + 4), 16);
                        sb.append((char) cp);
                        i += 4;
                        break;
                    default: sb.append(e);
                }
            } else {
                sb.append(c);
            }
        }
        throw err("cadena sin cerrar");
    }

    private Object readNumber() {
        int start = i;
        if (peek('-')) i++;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        boolean isDouble = false;
        if (i < s.length() && s.charAt(i) == '.') { isDouble = true; i++; while (i < s.length() && Character.isDigit(s.charAt(i))) i++; }
        if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) { isDouble = true; i++; if (i < s.length() && (s.charAt(i)=='+'||s.charAt(i)=='-')) i++; while (i < s.length() && Character.isDigit(s.charAt(i))) i++; }
        String num = s.substring(start, i);
        try {
            if (isDouble) return Double.parseDouble(num);
            long v = Long.parseLong(num);
            if (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) return (int) v;
            return v;
        } catch (NumberFormatException e) { return Double.parseDouble(num); }
    }

    private Boolean readBool() {
        if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
        if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
        throw err("booleano inválido");
    }

    private Object readNull() {
        if (s.startsWith("null", i)) { i += 4; return null; }
        throw err("null inválido");
    }

    private boolean peek(char c) { return i < s.length() && s.charAt(i) == c; }
    private void expect(char c) { ws(); if (i >= s.length() || s.charAt(i) != c) throw err("se esperaba '" + c + "'"); i++; }
    private RuntimeException err(String msg) { return new RuntimeException(msg + " en pos " + i); }
}
