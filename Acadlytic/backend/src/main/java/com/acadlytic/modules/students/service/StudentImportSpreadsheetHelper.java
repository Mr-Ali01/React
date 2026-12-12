package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.students.dto.BulkImportColumnDefinition;
import com.acadlytic.modules.students.dto.StudentImportTemplateMetadataResponse;
import com.acadlytic.modules.students.entity.ImportFileFormat;
import com.acadlytic.modules.students.entity.StudentImportRow;
import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.CSVWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class StudentImportSpreadsheetHelper {

    public static final int MAX_FILE_BYTES = 5 * 1024 * 1024;
    public static final int MAX_IMPORT_ROWS = 2000;

    public static final List<BulkImportColumnDefinition> COLUMNS = List.of(
            new BulkImportColumnDefinition("fullName", "Full Name *", true, "Student full name", "Ayesha Rahman"),
            new BulkImportColumnDefinition("gender", "Gender *", true, "MALE, FEMALE, OTHER, or PREFER_NOT_TO_SAY", "FEMALE"),
            new BulkImportColumnDefinition("dateOfBirth", "Date of Birth *", true, "Use YYYY-MM-DD (e.g. 2006-07-15) or a native XLSX date cell", "2006-07-15"),
            new BulkImportColumnDefinition("phone", "Mobile Number *", true, "Student contact mobile", "9876543210"),
            new BulkImportColumnDefinition("email", "Email *", true, "Valid student email address", "ayesha.rahman@college.edu"),
            new BulkImportColumnDefinition("hallTicketNumber", "Hall Ticket Number *", true, "Text-formatted unique Hall Ticket Number (preserves leading zeros)", "0026BCA001"),
            new BulkImportColumnDefinition("courseCode", "Course Code *", true, "Active college course code", "BCA"),
            new BulkImportColumnDefinition("batchCode", "Batch Code *", true, "Active batch code for the course", "BCA-2026"),
            new BulkImportColumnDefinition("sectionCode", "Section", false, "Required if batch requires sections", "A"),
            new BulkImportColumnDefinition("sectionRollNumber", "Section Roll No.", false, "Blank assigns automatically when a section is selected. Explicit values must be within section capacity.", "1"),
            new BulkImportColumnDefinition("admissionDate", "Admission Date *", true, "Use YYYY-MM-DD (e.g. 2026-07-01) or a native XLSX date cell", "2026-07-01"),
            new BulkImportColumnDefinition("startingSemesterNumber", "Starting Semester", false, "Positive integer (defaults to 1)", "1"),
            new BulkImportColumnDefinition("guardianName", "Guardian Name *", true, "Parent or guardian name", "Mohammed Rahman"),
            new BulkImportColumnDefinition("guardianPhone", "Guardian Mobile *", true, "Guardian contact mobile", "9876543211"),
            new BulkImportColumnDefinition("addressLine", "Address *", true, "Residential address", "Bengaluru, KA"),
            new BulkImportColumnDefinition("universityRegistrationNumber", "University Reg. No.", false, "Optional university enrollment number", "OU26BCA001"),
            new BulkImportColumnDefinition("electiveSubjectCodes", "Elective Subject Codes", false, "Comma-separated elective codes (for REGISTER_AND_ENROLL)", "")
    );

    private static final Map<String, String> NORMALIZED_HEADER_TO_KEY = buildHeaderLookup();

    private static Map<String, String> buildHeaderLookup() {
        Map<String, String> map = new LinkedHashMap<>();
        for (BulkImportColumnDefinition col : COLUMNS) {
            map.put(normalizeHeader(col.key()), col.key());
            map.put(normalizeHeader(col.label()), col.key());
        }
        map.put("fullname", "fullName");
        map.put("studentname", "fullName");
        map.put("dob", "dateOfBirth");
        map.put("dateofbirth", "dateOfBirth");
        map.put("mobile", "phone");
        map.put("mobilenumber", "phone");
        map.put("hallticket", "hallTicketNumber");
        map.put("hallticketno", "hallTicketNumber");
        map.put("hallticketnumber", "hallTicketNumber");
        map.put("course", "courseCode");
        map.put("coursecode", "courseCode");
        map.put("batch", "batchCode");
        map.put("batchcode", "batchCode");
        map.put("section", "sectionCode");
        map.put("sectioncode", "sectionCode");
        map.put("rollno", "sectionRollNumber");
        map.put("rollnumber", "sectionRollNumber");
        map.put("sectionrollno", "sectionRollNumber");
        map.put("sectionrollnumber", "sectionRollNumber");
        map.put("semester", "startingSemesterNumber");
        map.put("startingsemester", "startingSemesterNumber");
        map.put("startingsemesternumber", "startingSemesterNumber");
        map.put("guardian", "guardianName");
        map.put("guardianname", "guardianName");
        map.put("guardianmobile", "guardianPhone");
        map.put("guardianphone", "guardianPhone");
        map.put("address", "addressLine");
        map.put("addressline", "addressLine");
        map.put("universityregno", "universityRegistrationNumber");
        map.put("universityregistrationno", "universityRegistrationNumber");
        map.put("universityregistrationnumber", "universityRegistrationNumber");
        map.put("electivecodes", "electiveSubjectCodes");
        map.put("electivesubjectcodes", "electiveSubjectCodes");
        return map;
    }

    public record ParsedRow(
            int importRowNumber,
            Map<String, String> fields,
            boolean ambiguousHallTicketCell
    ) {}

    public record ParsedSpreadsheet(
            ImportFileFormat format,
            String sha256,
            List<String> headers,
            List<ParsedRow> rows
    ) {}

    public ParsedSpreadsheet parseFile(MultipartFile file, Map<String, String> customColumnMapping) {
        if (file == null || file.isEmpty()) {
            throw new AppException("IMPORT_FILE_EMPTY", "Uploaded import file is empty.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new AppException("IMPORT_FILE_TOO_LARGE",
                    "Import file exceeds the maximum allowed size of 5 MB.", HttpStatus.BAD_REQUEST);
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().trim();
        ImportFileFormat format = detectFormat(filename);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new AppException("IMPORT_FILE_READ_FAILED", "Unable to read uploaded file.", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > MAX_FILE_BYTES) {
            throw new AppException("IMPORT_FILE_TOO_LARGE",
                    "Import file exceeds the maximum allowed size of 5 MB.", HttpStatus.BAD_REQUEST);
        }
        String sha256 = sha256Hex(bytes);

        return switch (format) {
            case CSV -> parseCsv(bytes, sha256, customColumnMapping);
            case XLSX -> parseXlsx(bytes, sha256, customColumnMapping);
        };
    }

    public byte[] generateCsvTemplate() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            String[] headers = COLUMNS.stream().map(BulkImportColumnDefinition::label).toArray(String[]::new);
            String[] sample = COLUMNS.stream().map(c -> sanitizeCsvCell(c.sampleValue())).toArray(String[]::new);
            writer.writeNext(headers, false);
            writer.writeNext(sample, false);
        } catch (Exception ex) {
            throw new AppException("TEMPLATE_GENERATION_FAILED", "Unable to generate CSV template.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return out.toByteArray();
    }

    public byte[] generateXlsxTemplate(StudentImportTemplateMetadataResponse metadata) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            DataFormat dataFormat = wb.createDataFormat();
            CellStyle textStyle = wb.createCellStyle();
            textStyle.setDataFormat(dataFormat.getFormat("@"));

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Sheet studentsSheet = wb.createSheet("Students");
            Row headerRow = studentsSheet.createRow(0);
            Row sampleRow = studentsSheet.createRow(1);

            for (int i = 0; i < COLUMNS.size(); i++) {
                BulkImportColumnDefinition col = COLUMNS.get(i);
                Cell hCell = headerRow.createCell(i, CellType.STRING);
                hCell.setCellValue(col.label());
                hCell.setCellStyle(headerStyle);

                boolean isTextCol = "hallTicketNumber".equals(col.key())
                        || "phone".equals(col.key())
                        || "guardianPhone".equals(col.key())
                        || "universityRegistrationNumber".equals(col.key());
                if (isTextCol) {
                    studentsSheet.setDefaultColumnStyle(i, textStyle);
                }

                Cell sCell = sampleRow.createCell(i, CellType.STRING);
                sCell.setCellValue(col.sampleValue());
                if (isTextCol) {
                    sCell.setCellStyle(textStyle);
                }
                studentsSheet.setColumnWidth(i, 24 * 256);
            }

            // Pre-format Hall Ticket column cells as text for 500 template rows
            int htColIndex = 5;
            for (int r = 2; r <= 501; r++) {
                Row row = studentsSheet.createRow(r);
                Cell c = row.createCell(htColIndex, CellType.BLANK);
                c.setCellStyle(textStyle);
            }

            Sheet refSheet = wb.createSheet("Reference Data");
            Row refHeader = refSheet.createRow(0);
            refHeader.createCell(0, CellType.STRING).setCellValue("Category");
            refHeader.createCell(1, CellType.STRING).setCellValue("Code");
            refHeader.createCell(2, CellType.STRING).setCellValue("Name / Details");
            refHeader.createCell(3, CellType.STRING).setCellValue("Notes");
            int rIdx = 1;
            for (var c : metadata.courses()) {
                Row r = refSheet.createRow(rIdx++);
                r.createCell(0, CellType.STRING).setCellValue("COURSE");
                r.createCell(1, CellType.STRING).setCellValue(c.code());
                r.createCell(2, CellType.STRING).setCellValue(c.name());
                r.createCell(3, CellType.STRING).setCellValue("Semesters: 1-" + c.durationSemesters());
            }
            for (var b : metadata.batches()) {
                Row r = refSheet.createRow(rIdx++);
                r.createCell(0, CellType.STRING).setCellValue("BATCH");
                r.createCell(1, CellType.STRING).setCellValue(b.code());
                r.createCell(2, CellType.STRING).setCellValue(b.courseCode() + " / " + b.academicYearCode());
                r.createCell(3, CellType.STRING).setCellValue(b.sectionRequired() ? "Section Required" : "Section Optional");
            }
            for (var s : metadata.sections()) {
                Row r = refSheet.createRow(rIdx++);
                r.createCell(0, CellType.STRING).setCellValue("SECTION");
                r.createCell(1, CellType.STRING).setCellValue(s.code());
                r.createCell(2, CellType.STRING).setCellValue("Batch: " + s.batchCode() + " (" + s.name() + ")");
                r.createCell(3, CellType.STRING).setCellValue("Capacity: " + s.capacity());
            }
            for (int i = 0; i < 4; i++) {
                refSheet.setColumnWidth(i, 28 * 256);
            }

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new AppException("TEMPLATE_GENERATION_FAILED", "Unable to generate XLSX template.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public byte[] exportRowsReportCsv(List<StudentImportRow> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.writeNext(new String[]{
                    "Row Number", "Hall Ticket Number", "Validation Status",
                    "Execution Status", "Error Code", "Error Message",
                    "Created Student ID", "Created Enrollment ID"
            }, false);
            for (StudentImportRow row : rows) {
                writer.writeNext(new String[]{
                        String.valueOf(row.getImportRowNumber()),
                        sanitizeCsvCell(row.getNormalizedHallTicket()),
                        row.getValidationStatus().name(),
                        row.getExecutionStatus().name(),
                        sanitizeCsvCell(row.getErrorCode()),
                        sanitizeCsvCell(row.getErrorMessage()),
                        row.getCreatedStudentId() == null ? "" : String.valueOf(row.getCreatedStudentId()),
                        row.getCreatedEnrollmentId() == null ? "" : String.valueOf(row.getCreatedEnrollmentId())
                }, false);
            }
        } catch (Exception ex) {
            throw new AppException("REPORT_EXPORT_FAILED", "Unable to export CSV report.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return out.toByteArray();
    }

    public byte[] exportRowsReportXlsx(List<StudentImportRow> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Import Results");
            String[] headers = {
                    "Row Number", "Hall Ticket Number", "Validation Status",
                    "Execution Status", "Error Code", "Error Message",
                    "Created Student ID", "Created Enrollment ID"
            };
            Row hr = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                hr.createCell(i, CellType.STRING).setCellValue(headers[i]);
            }
            int idx = 1;
            for (StudentImportRow row : rows) {
                Row r = sheet.createRow(idx++);
                r.createCell(0, CellType.STRING).setCellValue(String.valueOf(row.getImportRowNumber()));
                r.createCell(1, CellType.STRING).setCellValue(nullSafe(row.getNormalizedHallTicket()));
                r.createCell(2, CellType.STRING).setCellValue(row.getValidationStatus().name());
                r.createCell(3, CellType.STRING).setCellValue(row.getExecutionStatus().name());
                r.createCell(4, CellType.STRING).setCellValue(nullSafe(row.getErrorCode()));
                r.createCell(5, CellType.STRING).setCellValue(nullSafe(row.getErrorMessage()));
                r.createCell(6, CellType.STRING).setCellValue(row.getCreatedStudentId() == null ? "" : String.valueOf(row.getCreatedStudentId()));
                r.createCell(7, CellType.STRING).setCellValue(row.getCreatedEnrollmentId() == null ? "" : String.valueOf(row.getCreatedEnrollmentId()));
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.setColumnWidth(i, 24 * 256);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new AppException("REPORT_EXPORT_FAILED", "Unable to export XLSX report.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public static String sanitizeCsvCell(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        char first = raw.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + raw;
        }
        return raw;
    }

    private ParsedSpreadsheet parseCsv(byte[] bytes, String sha256, Map<String, String> customMapping) {
        try (CSVReader reader = new CSVReaderBuilder(
                new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))
                .withCSVParser(new CSVParserBuilder().withSeparator(',').build())
                .build()) {
            List<String[]> all = reader.readAll();
            if (all.isEmpty()) {
                throw new AppException("IMPORT_HEADER_MISSING", "CSV file has no header row.", HttpStatus.BAD_REQUEST);
            }
            String[] rawHeaders = all.getFirst();
            if (rawHeaders.length > 0 && rawHeaders[0] != null && rawHeaders[0].startsWith("\uFEFF")) {
                rawHeaders[0] = rawHeaders[0].substring(1);
            }
            List<String> headers = new ArrayList<>();
            for (String h : rawHeaders) {
                headers.add(h == null ? "" : h.trim());
            }
            Map<Integer, String> indexToKey = resolveColumnMapping(headers, customColumnMapNormalized(customMapping));

            List<ParsedRow> parsedRows = new ArrayList<>();
            for (int i = 1; i < all.size(); i++) {
                String[] line = all.get(i);
                if (isEmptyCsvLine(line)) {
                    continue;
                }
                if (parsedRows.size() >= MAX_IMPORT_ROWS) {
                    throw new AppException("IMPORT_ROW_LIMIT_EXCEEDED",
                            "Import file exceeds the maximum limit of " + MAX_IMPORT_ROWS + " rows.",
                            HttpStatus.BAD_REQUEST);
                }
                Map<String, String> fields = new LinkedHashMap<>();
                for (Map.Entry<Integer, String> entry : indexToKey.entrySet()) {
                    int colIdx = entry.getKey();
                    String val = colIdx < line.length && line[colIdx] != null ? line[colIdx].trim() : "";
                    fields.put(entry.getValue(), val);
                }
                parsedRows.add(new ParsedRow(i + 1, fields, false));
            }
            if (parsedRows.isEmpty()) {
                throw new AppException("IMPORT_NO_DATA_ROWS", "Import file contains no student rows.", HttpStatus.BAD_REQUEST);
            }
            return new ParsedSpreadsheet(ImportFileFormat.CSV, sha256, headers, parsedRows);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("CSV_PARSE_FAILED", "Unable to parse CSV file: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    private ParsedSpreadsheet parseXlsx(byte[] bytes, String sha256, Map<String, String> customMapping) {
        ZipSecureFile.setMinInflateRatio(0.01d);
        ZipSecureFile.setMaxEntrySize(MAX_FILE_BYTES);
        ZipSecureFile.setMaxTextSize(MAX_FILE_BYTES);
        ZipSecureFile.setMaxFileCount(100);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            if (wb.getNumberOfSheets() == 0) {
                throw new AppException("IMPORT_HEADER_MISSING", "XLSX workbook contains no sheets.", HttpStatus.BAD_REQUEST);
            }
            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) {
                throw new AppException("IMPORT_HEADER_MISSING", "XLSX file has no header row.", HttpStatus.BAD_REQUEST);
            }
            int lastCol = headerRow.getLastCellNum();
            List<String> headers = new ArrayList<>();
            for (int c = 0; c < lastCol; c++) {
                headers.add(extractSimpleCellText(headerRow.getCell(c)));
            }
            Map<Integer, String> indexToKey = resolveColumnMapping(headers, customColumnMapNormalized(customMapping));

            List<ParsedRow> parsedRows = new ArrayList<>();
            for (int r = headerRow.getRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || isEmptyXlsxRow(row, indexToKey)) {
                    continue;
                }
                if (parsedRows.size() >= MAX_IMPORT_ROWS) {
                    throw new AppException("IMPORT_ROW_LIMIT_EXCEEDED",
                            "Import file exceeds the maximum limit of " + MAX_IMPORT_ROWS + " rows.",
                            HttpStatus.BAD_REQUEST);
                }
                Map<String, String> fields = new LinkedHashMap<>();
                boolean ambiguousHallTicket = false;
                for (Map.Entry<Integer, String> entry : indexToKey.entrySet()) {
                    String key = entry.getValue();
                    Cell cell = row.getCell(entry.getKey());
                    if ("hallTicketNumber".equals(key) && cell != null && cell.getCellType() != CellType.BLANK) {
                        if (cell.getCellType() == CellType.NUMERIC || cell.getCellType() == CellType.FORMULA) {
                            ambiguousHallTicket = true;
                            fields.put(key, "");
                            continue;
                        }
                    }
                    fields.put(key, extractCellValue(cell, key));
                }
                parsedRows.add(new ParsedRow(r + 1, fields, ambiguousHallTicket));
            }
            if (parsedRows.isEmpty()) {
                throw new AppException("IMPORT_NO_DATA_ROWS", "Import file contains no student rows.", HttpStatus.BAD_REQUEST);
            }
            return new ParsedSpreadsheet(ImportFileFormat.XLSX, sha256, headers, parsedRows);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("XLSX_PARSE_FAILED", "Unable to parse XLSX file: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    private Map<Integer, String> resolveColumnMapping(
            List<String> headers,
            Map<String, String> customNormalizedHeaderToKey) {
        Map<Integer, String> indexToKey = new LinkedHashMap<>();
        Map<String, Integer> firstColumnByKey = new LinkedHashMap<>();
        var seenExplicitHeaders = new java.util.HashSet<String>();
        for (int i = 0; i < headers.size(); i++) {
            String norm = normalizeHeader(headers.get(i));
            if (norm.isEmpty()) continue;
            String mappedKey = customNormalizedHeaderToKey.get(norm);
            if (mappedKey != null) {
                if (!seenExplicitHeaders.add(norm)) {
                    throw ambiguousMapping("Uploaded column '" + headers.get(i) + "' matches multiple source columns. Rename the duplicate headers.");
                }
            } else {
                mappedKey = NORMALIZED_HEADER_TO_KEY.get(norm);
            }
            if (mappedKey != null) {
                Integer previous = firstColumnByKey.putIfAbsent(mappedKey, i);
                if (previous != null) {
                    throw ambiguousMapping("Uploaded columns '" + headers.get(previous) + "' and '" + headers.get(i)
                            + "' both resolve to application field '" + mappedKey + "'. Use one source column per field.");
                }
                indexToKey.put(i, mappedKey);
            }
        }
        for (var mapping : customNormalizedHeaderToKey.entrySet()) {
            if (!seenExplicitHeaders.contains(mapping.getKey())) {
                throw new AppException("IMPORT_MAPPING_SOURCE_NOT_FOUND",
                        "Uploaded column not found for application field '" + mapping.getValue()
                                + "'. Enter the exact spreadsheet header.", HttpStatus.BAD_REQUEST);
            }
        }
        List<String> missingHeaders = new ArrayList<>();
        for (BulkImportColumnDefinition col : COLUMNS) {
            if (col.required() && !indexToKey.containsValue(col.key())) {
                missingHeaders.add(col.label());
            }
        }
        if (!missingHeaders.isEmpty()) {
            throw new AppException("IMPORT_REQUIRED_HEADERS_MISSING",
                    "Missing required columns: " + String.join(", ", missingHeaders),
                    HttpStatus.BAD_REQUEST);
        }
        return indexToKey;
    }

    private Map<String, String> customColumnMapNormalized(Map<String, String> customMapping) {
        Map<String, String> map = new LinkedHashMap<>();
        var targets = new java.util.HashSet<String>();
        if (customMapping == null) {
            return map;
        }
        for (Map.Entry<String, String> entry : customMapping.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey().trim();
            if (COLUMNS.stream().noneMatch(column -> column.key().equals(key))) {
                throw new AppException("IMPORT_MAPPING_FIELD_UNSUPPORTED",
                        "Unsupported application field '" + key + "' in Column Mapping. Use a template field key.", HttpStatus.BAD_REQUEST);
            }
            String source = normalizeHeader(entry.getValue());
            if (source.isEmpty()) {
                throw new AppException("IMPORT_COLUMN_MAPPING_INVALID",
                        "Enter an uploaded column header for application field '" + key + "'.", HttpStatus.BAD_REQUEST);
            }
            if (!targets.add(key)) {
                throw ambiguousMapping("Application field '" + key + "' is mapped more than once.");
            }
            if (map.putIfAbsent(source, key) != null) {
                throw ambiguousMapping("Source column '" + entry.getValue()
                        + "' is mapped to multiple application fields.");
            }
        }
        return map;
    }

    private AppException ambiguousMapping(String message) {
        return new AppException("IMPORT_COLUMN_MAPPING_AMBIGUOUS", message, HttpStatus.BAD_REQUEST);
    }

    static LocalDate parseImportDate(String value, String label) {
        String date = value.trim();
        if (date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            try {
                return LocalDate.parse(date);
            } catch (java.time.format.DateTimeParseException ignored) {
                // Report the same actionable error for invalid calendar dates.
            }
        }
        throw new AppException("INVALID_DATE_FORMAT",
                label + " must be a valid calendar date in YYYY-MM-DD format (for example, 2026-12-12).",
                HttpStatus.BAD_REQUEST);
    }

    private String extractCellValue(Cell cell, String key) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return "";
        }
        if (("dateOfBirth".equals(key) || "admissionDate".equals(key))
                && cell.getCellType() == CellType.NUMERIC
                && DateUtil.isCellDateFormatted(cell)) {
            LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
            return date.format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue().trim();
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            double num = cell.getNumericCellValue();
            if (num == Math.rint(num)) {
                return String.valueOf((long) num);
            }
            return String.valueOf(num);
        }
        if (cell.getCellType() == CellType.BOOLEAN) {
            return String.valueOf(cell.getBooleanCellValue());
        }
        return "";
    }

    private String extractSimpleCellText(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default -> "";
        };
    }

    private boolean isEmptyCsvLine(String[] line) {
        if (line == null || line.length == 0) return true;
        for (String cell : line) {
            if (cell != null && !cell.trim().isEmpty()) return false;
        }
        return true;
    }

    private boolean isEmptyXlsxRow(Row row, Map<Integer, String> indexToKey) {
        for (Integer colIdx : indexToKey.keySet()) {
            Cell cell = row.getCell(colIdx);
            if (cell != null && cell.getCellType() != CellType.BLANK) {
                if (cell.getCellType() != CellType.STRING || !cell.getStringCellValue().trim().isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private ImportFileFormat detectFormat(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".xlsx")) return ImportFileFormat.XLSX;
        if (lower.endsWith(".csv")) return ImportFileFormat.CSV;
        throw new AppException("UNSUPPORTED_IMPORT_FORMAT",
                "Only .xlsx and .csv files are supported for bulk student import.", HttpStatus.BAD_REQUEST);
    }

    private static String normalizeHeader(String header) {
        if (header == null) return "";
        return header.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception ex) {
            return "";
        }
    }

    private static String nullSafe(String s) {
        return s == null ? "" : s;
    }
}
