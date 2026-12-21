package com.example.transactions.fdel2.cli;

import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.fdel2.service.TransactionService;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Runs the CSV-backed L2 processor and emits a machine-readable JSON report. */
public final class TransactionServiceApplication {
    private static final Logger LOGGER =
            Logger.getLogger(TransactionServiceApplication.class.getName());
    private static final List<String> CSV_FIELDS = List.of(
            "transactionId", "requestId", "accountId", "transactionType",
            "amount", "currency", "sequenceNumber");

    /** Prevents instances of this command-line utility class. */
    private TransactionServiceApplication() {}

    /**
     * Loads the requested CSV, runs the processor, and writes its JSON report to stdout.
     *
     * @param args input path and optional transaction ID for one simulated transient failure
     */
    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2) {
            LOGGER.log(Level.SEVERE,
                    "Usage: java ...TransactionServiceApplication INPUT.csv [TRANSIENT_FAIL_ONCE_ID]");
            System.exit(2);
        }

        try {
            List<Map<String, String>> input = readCsv(Path.of(args[0]));
            Map<String, Integer> failurePlan = args.length == 2 ? Map.of(args[1], 1) : Map.of();
            TransactionService service = new TransactionService(2, failurePlan);
            service.processBatch(input);
            PrintWriter output = new PrintWriter(System.out, false, StandardCharsets.UTF_8);
            writeReport(service, output);
        } catch (IOException | IllegalArgumentException error) {
            LOGGER.log(Level.SEVERE, "Input or output error", error);
            System.exit(2);
        }
    }

    /**
     * Reads rows using the documented header and rejects malformed column counts.
     *
     * @param path CSV input file
     * @return transaction rows mapped by field name
     * @throws IOException if the input file cannot be read
     * @throws IllegalArgumentException if the header or a row is malformed
     */
    private static List<Map<String, String>> readCsv(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("CSV file is empty");
        }

        String[] header = lines.getFirst().split(",", -1);
        if (!List.of(header).equals(CSV_FIELDS)) {
            throw new IllegalArgumentException(
                    "CSV header must be: " + String.join(",", CSV_FIELDS));
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (int lineNumber = 2; lineNumber <= lines.size(); lineNumber++) {
            String line = lines.get(lineNumber - 1);
            if (line.isBlank()) {
                continue;
            }
            String[] cells = line.split(",", -1);
            if (cells.length != header.length) {
                throw new IllegalArgumentException("wrong number of columns on line " + lineNumber);
            }
            Map<String, String> row = new HashMap<>();
            for (int column = 0; column < header.length; column++) {
                row.put(header[column], cells[column].trim());
            }
            rows.add(row);
        }
        return rows;
    }

    /**
     * Writes one deterministic JSON document containing results, status counts, and balances.
     *
     * @param service completed processor whose state is reported
     * @param output destination writer
     * @throws IOException if the report cannot be written
     */
    private static void writeReport(TransactionService service, PrintWriter output)
            throws IOException {
        StringBuilder json = new StringBuilder("{\n  \"results\": [");
        for (TransactionResult result : service.results()) {
            if (json.charAt(json.length() - 1) != '[') {
                json.append(',');
            }
            json.append("\n    {\"transactionId\":")
                    .append(jsonString(result.getTransactionId()))
                    .append(",\"requestId\":")
                    .append(jsonString(result.getRequestId()))
                    .append(",\"status\":")
                    .append(jsonString(result.getStatus().name()))
                    .append(",\"attempts\":")
                    .append(result.getAttempts())
                    .append(",\"error\":")
                    .append(jsonString(result.getError()))
                    .append('}');
        }
        if (!service.results().isEmpty()) {
            json.append('\n').append("  ");
        }
        json.append("],\n  \"summary\": {");
        service.summary().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEachOrdered(entry -> {
                    if (json.charAt(json.length() - 1) != '{') {
                        json.append(',');
                    }
                    json.append("\n    ")
                            .append(jsonString(entry.getKey().name()))
                            .append(": ")
                            .append(entry.getValue());
                });
        json.append("\n  },\n  \"balances\": {");
        service.balances().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEachOrdered(entry -> {
                    if (json.charAt(json.length() - 1) != '{') {
                        json.append(',');
                    }
                    json.append("\n    ")
                            .append(jsonString(entry.getKey()))
                            .append(": ")
                            .append(jsonString(entry.getValue().toPlainString()));
                });
        json.append("\n  }\n}\n");

        output.print(json);
        output.flush();
        if (output.checkError()) {
            throw new IOException("failed to write processing report");
        }
    }

    /**
     * Encodes a nullable Java string as a valid JSON string or the JSON null literal.
     *
     * @param value value to encode
     * @return escaped JSON representation
     */
    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder escaped = new StringBuilder("\"");
        for (char character : value.toCharArray()) {
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
