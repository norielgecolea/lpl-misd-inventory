package org.lpu.nors.codes.asset.personnel.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PersonnelSpreadsheetParser {

    public static final int MAX_ROWS = 5000;

    private PersonnelSpreadsheetParser() {
    }

    public record PersonnelRow(
            int line,
            String employeeNo,
            String name,
            String department,
            String position,
            String email
    ) {
    }

    public static List<PersonnelRow> parse(String filename, byte[] bytes) {
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".xlsx") || lower.endsWith(".xls")) {
            return parseExcel(bytes);
        }
        if (lower.endsWith(".csv") || lower.isBlank()) {
            return parseCsv(bytes);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a CSV or Excel file");
    }

    private static List<PersonnelRow> parseCsv(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        String[] lines = text.split("\\R");
        if (lines.length == 0 || lines[0].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file must include employeeNo and name columns");
        }
        Map<String, Integer> headers = mapHeaders(splitCsv(lines[0]));
        requireColumns(headers);
        List<PersonnelRow> rows = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            if (rows.size() >= MAX_ROWS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import is limited to " + MAX_ROWS + " rows");
            }
            List<String> cells = splitCsv(lines[i]);
            rows.add(new PersonnelRow(
                    i + 1,
                    at(cells, headers.get("employeeNo")),
                    at(cells, headers.get("name")),
                    at(cells, headers.get("department")),
                    at(cells, headers.get("position")),
                    at(cells, headers.get("email"))
            ));
        }
        return rows;
    }

    static List<String> splitCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (quoted) {
                if (character == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    current.append(character);
                }
            } else if (character == '"') {
                quoted = true;
            } else if (character == ',') {
                cells.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(character);
            }
        }
        cells.add(current.toString().trim());
        return cells;
    }

    private static List<PersonnelRow> parseExcel(byte[] bytes) {
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            var sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet has no sheets");
            }
            Row header = sheet.getRow(0);
            if (header == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet header row is missing");
            }
            DataFormatter formatter = new DataFormatter();
            List<String> names = new ArrayList<>();
            int last = header.getLastCellNum();
            for (int column = 0; column < last; column++) {
                Cell cell = header.getCell(column);
                names.add(cell == null ? "" : formatter.formatCellValue(cell));
            }
            Map<String, Integer> headers = mapHeaders(names);
            requireColumns(headers);
            List<PersonnelRow> rows = new ArrayList<>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || blankRow(row, formatter)) {
                    continue;
                }
                if (rows.size() >= MAX_ROWS) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import is limited to " + MAX_ROWS + " rows");
                }
                rows.add(new PersonnelRow(
                        i + 1,
                        cell(row, headers.get("employeeNo"), formatter),
                        cell(row, headers.get("name"), formatter),
                        cell(row, headers.get("department"), formatter),
                        cell(row, headers.get("position"), formatter),
                        cell(row, headers.get("email"), formatter)
                ));
            }
            return rows;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Excel file could not be read");
        }
    }

    private static boolean blankRow(Row row, DataFormatter formatter) {
        for (Cell cell : row) {
            if (!formatter.formatCellValue(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static String cell(Row row, Integer index, DataFormatter formatter) {
        if (index == null) {
            return "";
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            double number = cell.getNumericCellValue();
            if (number == Math.rint(number) && !Double.isInfinite(number)) {
                return Long.toString((long) number);
            }
        }
        return formatter.formatCellValue(cell).trim();
    }

    private static Map<String, Integer> mapHeaders(List<String> names) {
        Map<String, Integer> mapped = new LinkedHashMap<>();
        for (int index = 0; index < names.size(); index++) {
            String key = alias(canonical(names.get(index)));
            if (!key.isBlank()) {
                mapped.putIfAbsent(key, index);
            }
        }
        return mapped;
    }

    private static void requireColumns(Map<String, Integer> headers) {
        if (!headers.containsKey("employeeNo") || !headers.containsKey("name")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The file must include employeeNo and name columns");
        }
    }

    private static String at(List<String> cells, Integer index) {
        if (index == null || index < 0 || index >= cells.size()) {
            return "";
        }
        return cells.get(index).trim();
    }

    private static String canonical(String header) {
        return header == null ? "" : header.trim().toLowerCase(Locale.ROOT).replace("\uFEFF", "").trim();
    }

    private static String alias(String header) {
        return switch (header.replace(" ", "").replace("_", "")) {
            case "employeeno", "employeeid", "empid", "idnumber" -> "employeeNo";
            case "fullname", "employeename" -> "name";
            case "dept", "departmentname" -> "department";
            case "jobtitle", "designation" -> "position";
            case "lpuemail", "emailaddress" -> "email";
            default -> header;
        };
    }
}
