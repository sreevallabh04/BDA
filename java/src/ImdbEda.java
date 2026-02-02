/*
 * Phase 2 — Data Exploration (EDA) Using Java
 *
 * Input:
 *   ../python/imdb_movies.csv
 *
 * This program performs standard data exploration steps:
 *  - Load the CSV file
 *  - Display raw dataset (input)
 *  - Dataset overview (rows, columns)
 *  - Data type identification
 *  - Missing value detection and handling
 *  - Duplicate record detection and removal
 *  - Descriptive statistics (min, max, mean for numeric columns)
 *  - Sorting (by IMDb rating desc)
 *  - Filtering (movies after year 2000)
 *  - (Optional) Normalization (min-max scaling for Rating and Votes)
 *
 * Each step prints:
 *  - brief explanation
 *  - input preview
 *  - output preview
 * and writes an intermediate CSV snapshot to java/out/
 *
 * Note:
 * This is a lightweight academic implementation (no external libraries),
 * designed to be explainable in a viva.
 */

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ImdbEda {

    private static final String CSV_NAME = "imdb_movies.csv";
    private static final String[] CSV_CANDIDATES = {
        "../python/" + CSV_NAME,   // when run from java/
        "../../python/" + CSV_NAME // when run from java/src/
    };
    private static final String OUT_DIR = "out";

    private static final int PREVIEW_ROWS = 12;
    private static final DecimalFormat DF = new DecimalFormat("0.####");

    static class Row {
        Integer rank;      // numeric
        String title;      // string
        Integer year;      // numeric
        Double rating;     // numeric
        Integer votes;     // numeric

        Row(Integer rank, String title, Integer year, Double rating, Integer votes) {
            this.rank = rank;
            this.title = title;
            this.year = year;
            this.rating = rating;
            this.votes = votes;
        }
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US); // stable decimal formatting
        ensureOutDir();

        System.out.println("=== Phase 2: Java EDA on IMDb dataset ===");
        String inputCsv = resolveCsvPath();
        System.out.println("Input file: " + inputCsv);
        System.out.println();

        // Step 1: Load CSV
        List<String> header = new ArrayList<>();
        List<Row> raw = loadCsv(inputCsv, header);
        step("Step 1: Load CSV",
                "Load the CSV into Java objects (one row per movie).",
                raw, header, raw, header,
                "01_loaded.csv");

        // Step 2: Dataset overview
        datasetOverview(raw, header);
        writeCsv("02_overview_same.csv", header, raw);
        System.out.println();

        // Step 3: Data type identification
        identifyDataTypes();
        writeCsv("03_types_same.csv", header, raw);
        System.out.println();

        // Step 4: Missing value detection + handling
        List<Row> missingHandled = handleMissingValues(raw);
        step("Step 4: Missing values",
                """
                Detect missing values and handle them using simple academic rules:
                - rank/year/rating: rows with missing critical values are removed
                - votes: missing votes are replaced with 0""",
                raw, header, missingHandled, header,
                "04_missing_handled.csv");

        // Step 5: Duplicate detection + removal
        List<Row> deduped = removeDuplicates(missingHandled);
        step("Step 5: Duplicate records",
                "Detect duplicate movies using (title + year) as a natural key and keep the first occurrence.",
                missingHandled, header, deduped, header,
                "05_deduplicated.csv");

        // Step 6: Descriptive statistics
        descriptiveStats(deduped);
        writeCsv("06_stats_same.csv", header, deduped);
        System.out.println();

        // Step 7: Sorting
        List<Row> sortedByRating = new ArrayList<>(deduped);
        sortedByRating.sort(Comparator.comparing((Row r) -> r.rating).reversed().thenComparing(r -> r.rank));
        step("Step 7: Sorting",
                "Sort movies by IMDb Rating (descending). Ties are broken by Rank (ascending).",
                deduped, header, sortedByRating, header,
                "07_sorted_by_rating.csv");

        // Step 8: Filtering
        List<Row> after2000 = filterAfterYear(sortedByRating, 2000);
        step("Step 8: Filtering",
                "Filter movies released after the year 2000 (year > 2000).",
                sortedByRating, header, after2000, header,
                "08_filtered_after_2000.csv");

        // Step 9: Normalization (optional but preferred)
        List<String> normHeader = new ArrayList<>(header);
        normHeader.add("Rating (MinMax)");
        normHeader.add("Votes (MinMax)");
        List<List<String>> normalizedTable = normalizeMinMax(after2000);
        stepTable("Step 9 (Optional): Normalization",
                """
                Apply Min-Max normalization to Rating and Votes in the filtered dataset.
                Formula: x' = (x - min) / (max - min)""",
                after2000, header,
                normalizedTable, normHeader,
                "09_normalized_minmax.csv");

        System.out.println("=== EDA completed. Intermediate outputs saved to java/out/ ===");
    }

    // ----------------------------
    // Step helpers (printing + CSV)
    // ----------------------------

    private static void step(String title, String explanation,
                             List<Row> inputRows, List<String> inputHeader,
                             List<Row> outputRows, List<String> outputHeader,
                             String outFile) throws IOException {
        System.out.println("## " + title);
        System.out.println(explanation);
        System.out.println();

        System.out.println("-- Input preview --");
        printPreview(inputHeader, inputRows, PREVIEW_ROWS);
        System.out.println();

        System.out.println("-- Output preview --");
        printPreview(outputHeader, outputRows, PREVIEW_ROWS);
        System.out.println();

        writeCsv(outFile, outputHeader, outputRows);
        System.out.println("Saved: " + OUT_DIR + "/" + outFile);
        System.out.println();
    }

    private static void stepTable(String title, String explanation,
                                  List<Row> inputRows, List<String> inputHeader,
                                  List<List<String>> outputTable, List<String> outputHeader,
                                  String outFile) throws IOException {
        System.out.println("## " + title);
        System.out.println(explanation);
        System.out.println();

        System.out.println("-- Input preview --");
        printPreview(inputHeader, inputRows, PREVIEW_ROWS);
        System.out.println();

        System.out.println("-- Output preview --");
        printPreviewTable(outputHeader, outputTable, PREVIEW_ROWS);
        System.out.println();

        writeCsvTable(outFile, outputHeader, outputTable);
        System.out.println("Saved: " + OUT_DIR + "/" + outFile);
        System.out.println();
    }

    private static void datasetOverview(List<Row> rows, List<String> header) {
        System.out.println("## Step 2: Dataset overview");
        System.out.println("Counts rows and columns to understand dataset size.");
        System.out.println();
        System.out.println("Columns (" + header.size() + "): " + header);
        System.out.println("Rows: " + rows.size());
    }

    private static void identifyDataTypes() {
        System.out.println("## Step 3: Data type identification");
        System.out.println("Identify the data types for each column based on the schema:");
        System.out.println("- Rank: Integer");
        System.out.println("- Movie Title: String");
        System.out.println("- Release Year: Integer");
        System.out.println("- IMDb Rating: Double");
        System.out.println("- Number of Votes: Integer");
    }

    private static void descriptiveStats(List<Row> rows) {
        System.out.println("## Step 6: Descriptive statistics");
        System.out.println("Compute min, max, and mean for numeric columns: Rank, Year, Rating, Votes.");
        System.out.println();

        statsInt("Rank", rows, r -> r.rank);
        statsInt("Release Year", rows, r -> r.year);
        statsDouble("IMDb Rating", rows, r -> r.rating);
        statsInt("Number of Votes", rows, r -> r.votes);
    }

    // ----------------------------
    // Data loading / writing
    // ----------------------------

    /** Resolves CSV path so it works when run from java/ or java/src/. */
    private static String resolveCsvPath() throws IOException {
        for (String candidate : CSV_CANDIDATES) {
            File f = new File(candidate);
            if (f.exists()) return candidate;
        }
        throw new IOException(
            "CSV not found. Tried: " + String.join(", ", CSV_CANDIDATES)
            + ". Run from BDA/java/ with: java -cp bin ImdbEda");
    }

    private static List<Row> loadCsv(String path, List<String> headerOut) throws IOException {
        File f = new File(path);
        if (!f.exists()) {
            throw new IOException("CSV not found at: " + f.getAbsolutePath());
        }

        try (BufferedReader br = new BufferedReader(new FileReader(f, StandardCharsets.UTF_8))) {
            String headerLine = br.readLine();
            if (headerLine == null) throw new IOException("CSV is empty.");
            List<String> header = parseCsvLine(headerLine);
            headerOut.clear();
            headerOut.addAll(header);

            Map<String, Integer> idx = headerIndex(header);
            requireColumns(idx, "Rank", "Movie Title", "Release Year", "IMDb Rating", "Number of Votes");

            List<Row> rows = new ArrayList<>();
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                List<String> fields = parseCsvLine(line);
                Row r = parseRow(fields, idx);
                rows.add(r);
            }
            return rows;
        }
    }

    private static Row parseRow(List<String> fields, Map<String, Integer> idx) {
        String rankS = getField(fields, idx.get("Rank"));
        String title = getField(fields, idx.get("Movie Title"));
        String yearS = getField(fields, idx.get("Release Year"));
        String ratingS = getField(fields, idx.get("IMDb Rating"));
        String votesS = getField(fields, idx.get("Number of Votes"));

        Integer rank = tryParseInt(rankS);
        Integer year = tryParseInt(yearS);
        Double rating = tryParseDouble(ratingS);
        Integer votes = tryParseInt(votesS);

        return new Row(rank, title, year, rating, votes);
    }

    private static void writeCsv(String outName, List<String> header, List<Row> rows) throws IOException {
        File out = new File(OUT_DIR, outName);
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(out, StandardCharsets.UTF_8))) {
            bw.write(toCsvLine(header));
            bw.newLine();
            for (Row r : rows) {
                List<String> fields = new ArrayList<>();
                fields.add(valueOrEmpty(r.rank));
                fields.add(valueOrEmpty(r.title));
                fields.add(valueOrEmpty(r.year));
                fields.add(valueOrEmpty(r.rating));
                fields.add(valueOrEmpty(r.votes));
                bw.write(toCsvLine(fields));
                bw.newLine();
            }
        }
    }

    private static void writeCsvTable(String outName, List<String> header, List<List<String>> table) throws IOException {
        File out = new File(OUT_DIR, outName);
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(out, StandardCharsets.UTF_8))) {
            bw.write(toCsvLine(header));
            bw.newLine();
            for (List<String> row : table) {
                bw.write(toCsvLine(row));
                bw.newLine();
            }
        }
    }

    // ----------------------------
    // EDA operations
    // ----------------------------

    private static List<Row> handleMissingValues(List<Row> rows) {
        int removed = 0;
        int votesFilled = 0;
        List<Row> out = new ArrayList<>();

        for (Row r : rows) {
            boolean criticalMissing =
                    isMissing(r.rank) || isMissing(r.title) || isMissing(r.year) || isMissing(r.rating);
            if (criticalMissing) {
                removed++;
                continue;
            }
            Integer votes = r.votes;
            if (isMissing(votes)) {
                votes = 0;
                votesFilled++;
            }
            out.add(new Row(r.rank, r.title, r.year, r.rating, votes));
        }

        System.out.println("Missing value report:");
        System.out.println("- Rows removed (missing critical fields): " + removed);
        System.out.println("- Votes filled with 0: " + votesFilled);
        System.out.println();
        return out;
    }

    private static List<Row> removeDuplicates(List<Row> rows) {
        int duplicates = 0;
        Set<String> seen = new HashSet<>();
        List<Row> out = new ArrayList<>();

        for (Row r : rows) {
            String key = (r.title == null ? "" : r.title.trim().toLowerCase()) + "||" + r.year;
            if (seen.contains(key)) {
                duplicates++;
                continue;
            }
            seen.add(key);
            out.add(r);
        }

        System.out.println("Duplicate report:");
        System.out.println("- Duplicates removed: " + duplicates);
        System.out.println();
        return out;
    }

    private static List<Row> filterAfterYear(List<Row> rows, int yearThreshold) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) {
            if (r.year != null && r.year > yearThreshold) out.add(r);
        }
        System.out.println("Filter result: kept " + out.size() + " rows where Release Year > " + yearThreshold);
        System.out.println();
        return out;
    }

    private static List<List<String>> normalizeMinMax(List<Row> rows) {
        // Compute min/max for rating and votes
        double minRating = Double.POSITIVE_INFINITY, maxRating = Double.NEGATIVE_INFINITY;
        int minVotes = Integer.MAX_VALUE, maxVotes = Integer.MIN_VALUE;

        for (Row r : rows) {
            if (r.rating != null) {
                minRating = Math.min(minRating, r.rating);
                maxRating = Math.max(maxRating, r.rating);
            }
            if (r.votes != null) {
                minVotes = Math.min(minVotes, r.votes);
                maxVotes = Math.max(maxVotes, r.votes);
            }
        }

        double ratingDen = (maxRating - minRating);
        double votesDen = (double) (maxVotes - minVotes);

        List<List<String>> table = new ArrayList<>();
        for (Row r : rows) {
            double ratingScaled = (ratingDen == 0.0) ? 0.0 : (r.rating - minRating) / ratingDen;
            double votesScaled = (votesDen == 0.0) ? 0.0 : (r.votes - minVotes) / votesDen;

            List<String> row = new ArrayList<>();
            row.add(valueOrEmpty(r.rank));
            row.add(valueOrEmpty(r.title));
            row.add(valueOrEmpty(r.year));
            row.add(valueOrEmpty(r.rating));
            row.add(valueOrEmpty(r.votes));
            row.add(DF.format(ratingScaled));
            row.add(DF.format(votesScaled));
            table.add(row);
        }

        System.out.println("Normalization ranges:");
        System.out.println("- Rating min=" + DF.format(minRating) + ", max=" + DF.format(maxRating));
        System.out.println("- Votes  min=" + minVotes + ", max=" + maxVotes);
        System.out.println();
        return table;
    }

    // ----------------------------
    // Stats utilities
    // ----------------------------

    private interface IntGetter { Integer get(Row r); }
    private interface DoubleGetter { Double get(Row r); }

    private static void statsInt(String name, List<Row> rows, IntGetter g) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        long sum = 0;
        int n = 0;
        for (Row r : rows) {
            Integer v = g.get(r);
            if (v == null) continue;
            min = Math.min(min, v);
            max = Math.max(max, v);
            sum += v;
            n++;
        }
        double mean = (n == 0) ? 0.0 : (double) sum / n;
        System.out.println(name + " -> min=" + min + ", max=" + max + ", mean=" + DF.format(mean));
    }

    private static void statsDouble(String name, List<Row> rows, DoubleGetter g) {
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        double sum = 0.0;
        int n = 0;
        for (Row r : rows) {
            Double v = g.get(r);
            if (v == null) continue;
            min = Math.min(min, v);
            max = Math.max(max, v);
            sum += v;
            n++;
        }
        double mean = (n == 0) ? 0.0 : sum / n;
        System.out.println(name + " -> min=" + DF.format(min) + ", max=" + DF.format(max) + ", mean=" + DF.format(mean));
    }

    // ----------------------------
    // Printing utilities
    // ----------------------------

    private static void printPreview(List<String> header, List<Row> rows, int limit) {
        List<List<String>> table = new ArrayList<>();
        for (Row r : rows) {
            List<String> fields = new ArrayList<>();
            fields.add(valueOrEmpty(r.rank));
            fields.add(valueOrEmpty(r.title));
            fields.add(valueOrEmpty(r.year));
            fields.add(valueOrEmpty(r.rating));
            fields.add(valueOrEmpty(r.votes));
            table.add(fields);
        }
        printPreviewTable(header, table, limit);
    }

    private static void printPreviewTable(List<String> header, List<List<String>> table, int limit) {
        int rowsToShow = Math.min(limit, table.size());
        System.out.println(header);
        for (int i = 0; i < rowsToShow; i++) {
            System.out.println(table.get(i));
        }
        if (table.size() > rowsToShow) {
            System.out.println("... (" + (table.size() - rowsToShow) + " more rows)");
        }
    }

    // ----------------------------
    // CSV parsing/writing (simple, explainable)
    // ----------------------------

    private static List<String> parseCsvLine(String line) {
        // Minimal CSV parser supporting quoted fields and commas inside quotes.
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                // Handle escaped quotes ("")
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    private static String toCsvLine(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCsv(fields.get(i)));
        }
        return sb.toString();
    }

    private static String escapeCsv(String s) {
        if (s == null) return "";
        boolean mustQuote = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        if (!mustQuote) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static Map<String, Integer> headerIndex(List<String> header) {
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            idx.put(header.get(i), i);
        }
        return idx;
    }

    private static void requireColumns(Map<String, Integer> idx, String... cols) throws IOException {
        for (String c : cols) {
            if (!idx.containsKey(c)) throw new IOException("Missing required column: " + c);
        }
    }

    private static String getField(List<String> fields, int i) {
        if (i < 0 || i >= fields.size()) return "";
        return fields.get(i);
    }

    // ----------------------------
    // Parsing helpers
    // ----------------------------

    private static Integer tryParseInt(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        // Remove non-digits (commas, spaces)
        t = t.replaceAll("[^0-9\\-]", "");
        if (t.isEmpty() || t.equals("-")) return null;
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double tryParseDouble(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        t = t.replaceAll("[^0-9\\-\\.]", "");
        if (t.isEmpty() || t.equals("-") || t.equals(".")) return null;
        try {
            return Double.valueOf(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isMissing(Object o) {
        if (o == null) return true;
        if (o instanceof String s) return s.trim().isEmpty();
        return false;
    }

    private static String valueOrEmpty(Object o) {
        return (o == null) ? "" : String.valueOf(o);
    }

    private static void ensureOutDir() {
        File d = new File(OUT_DIR);
        if (!d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
    }
}

