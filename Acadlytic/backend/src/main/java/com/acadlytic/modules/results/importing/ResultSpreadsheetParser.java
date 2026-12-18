package com.acadlytic.modules.results.importing;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultImportDtos.ImportFileFormat;
import com.acadlytic.modules.results.dto.ResultImportDtos.InspectionResult;
import com.acadlytic.modules.results.dto.ResultImportDtos.SampleCell;
import com.acadlytic.modules.results.dto.ResultImportDtos.SheetInfo;
import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.SAXParserFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
public class ResultSpreadsheetParser {
    private static final byte[] ZIP_MAGIC = {0x50, 0x4B, 0x03, 0x04};
    private static final byte[] OLE2_MAGIC = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

    private final ResultParserProperties limits;

    public ResultSpreadsheetParser(ResultParserProperties limits) {
        this.limits = limits;
    }

    public record ParsedCell(
            int columnIndex,
            String columnRef,
            String rawToken,
            String cellType,
            boolean potentialLeadingZeroLoss) {}

    public record ParsedDataRow(
            int rowNumber,
            List<ParsedCell> cells) {}

    public record ParsedSheet(
            String sheetName,
            List<String> headerPaths,
            List<List<String>> rawHeaderRows,
            List<ParsedDataRow> rows) {}

    public record ParsedWorkbook(
            ImportFileFormat format,
            String fileDigest,
            long fileSizeBytes,
            List<SheetInfo> allSheets,
            List<ParsedSheet> parsedSheets,
            List<String> diagnostics,
            long parseDurationMs,
            long visitedCells,
            long expandedBytes) {}

    public ImportFileFormat detectAndValidateFormat(byte[] bytes, String filename) {
        if (bytes == null || bytes.length == 0) {
            throw new AppException("RESULT_IMPORT_EMPTY", "Uploaded spreadsheet file is empty.", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > limits.getMaxUploadBytes()) {
            throw new AppException("RESULT_IMPORT_TOO_LARGE",
                    "Uploaded file exceeds maximum allowed size of " + limits.getMaxUploadBytes() + " bytes.",
                    HttpStatus.BAD_REQUEST);
        }
        if (startsWith(bytes, OLE2_MAGIC)) {
            throw new AppException("RESULT_IMPORT_UNSUPPORTED_FORMAT",
                    "Legacy XLS or encrypted OLE2 workbooks are not supported. Upload an unencrypted XLSX or CSV file.",
                    HttpStatus.BAD_REQUEST);
        }
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT).trim();
        if (lower.endsWith(".xlsm") || lower.endsWith(".xls") || lower.endsWith(".pdf")) {
            throw new AppException("RESULT_IMPORT_UNSUPPORTED_FORMAT",
                    "Unsupported file format; only XLSX and CSV are supported.", HttpStatus.BAD_REQUEST);
        }
        if (startsWith(bytes, ZIP_MAGIC)) {
            return ImportFileFormat.XLSX;
        }
        if (lower.endsWith(".xlsx")) {
            throw new AppException("RESULT_IMPORT_MALFORMED",
                    "File has .xlsx extension but is not a valid ZIP/XLSX container.", HttpStatus.BAD_REQUEST);
        }
        for (int i = 0; i < Math.min(bytes.length, 512); i++) {
            if (bytes[i] == 0) {
                throw new AppException("RESULT_IMPORT_MALFORMED",
                        "Binary content is not a valid UTF-8 CSV or XLSX file.", HttpStatus.BAD_REQUEST);
            }
        }
        return ImportFileFormat.CSV;
    }

    public InspectionResult inspect(byte[] bytes, String filename) {
        ImportFileFormat format = detectAndValidateFormat(bytes, filename);
        String digest = sha256Hex(bytes);
        long startNs = System.nanoTime();

        if (format == ImportFileFormat.CSV) {
            ParsedWorkbook wb = parseCsvInternal(bytes, digest, 1, 1, limits.getSamplePreviewRows(), startNs);
            List<List<String>> sampleHeaders = wb.parsedSheets().isEmpty()
                    ? List.of() : wb.parsedSheets().getFirst().rawHeaderRows();
            List<List<SampleCell>> sampleRows = wb.parsedSheets().isEmpty()
                    ? List.of()
                    : wb.parsedSheets().getFirst().rows().stream()
                    .limit(limits.getSamplePreviewRows())
                    .map(r -> r.cells().stream()
                            .map(c -> new SampleCell(c.rawToken(), c.cellType(), c.potentialLeadingZeroLoss()))
                            .toList())
                    .toList();
            return new InspectionResult(format, digest, bytes.length, wb.allSheets(),
                    sampleHeaders, sampleRows, wb.diagnostics(), wb.parseDurationMs(),
                    wb.visitedCells(), wb.expandedBytes());
        }

        ParsedWorkbook wb = parseXlsxInternal(bytes, digest, List.of(), 1, 1, limits.getSamplePreviewRows(), true, startNs);
        List<List<String>> sampleHeaders = wb.parsedSheets().isEmpty()
                ? List.of() : wb.parsedSheets().getFirst().rawHeaderRows();
        List<List<SampleCell>> sampleRows = wb.parsedSheets().isEmpty()
                ? List.of()
                : wb.parsedSheets().getFirst().rows().stream()
                .limit(limits.getSamplePreviewRows())
                .map(r -> r.cells().stream()
                        .map(c -> new SampleCell(c.rawToken(), c.cellType(), c.potentialLeadingZeroLoss()))
                        .toList())
                .toList();
        return new InspectionResult(format, digest, bytes.length, wb.allSheets(),
                sampleHeaders, sampleRows, wb.diagnostics(), wb.parseDurationMs(),
                wb.visitedCells(), wb.expandedBytes());
    }

    public ParsedWorkbook parseForMapping(byte[] bytes, String filename, List<String> selectedSheets,
                                        int headerStartRow, int headerRowCount) {
        ImportFileFormat format = detectAndValidateFormat(bytes, filename);
        if (headerRowCount < 1 || headerRowCount > limits.getMaxHeaderRowsPerSheet()) {
            throw new AppException("RESULT_IMPORT_HEADER_DEPTH_EXCEEDED",
                    "Header row count must be between 1 and " + limits.getMaxHeaderRowsPerSheet() + ".",
                    HttpStatus.BAD_REQUEST);
        }
        String digest = sha256Hex(bytes);
        long startNs = System.nanoTime();
        if (format == ImportFileFormat.CSV) {
            return parseCsvInternal(bytes, digest, headerStartRow, headerRowCount, limits.getMaxDataRows(), startNs);
        }
        return parseXlsxInternal(bytes, digest, selectedSheets, headerStartRow, headerRowCount,
                limits.getMaxDataRows(), false, startNs);
    }

    public static String sanitizeSpreadsheetCell(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        char first = raw.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + raw;
        }
        return raw;
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }

    private ParsedWorkbook parseCsvInternal(byte[] bytes, String digest, int headerStartRow, int headerRowCount,
                                            int maxRows, long startNs) {
        List<String> diagnostics = new ArrayList<>();
        long visitedCells = 0;
        List<List<String>> rawHeaderRows = new ArrayList<>();
        List<ParsedDataRow> dataRows = new ArrayList<>();

        try (CSVReader reader = new CSVReaderBuilder(
                new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))
                .withCSVParser(new CSVParserBuilder().withSeparator(',').build())
                .withMultilineLimit(limits.getMaxCsvMultilineLines())
                .build()) {
            String[] line;
            int rowNum = 0;
            while ((line = reader.readNext()) != null) {
                checkBudget(startNs, visitedCells);
                rowNum++;
                if (rowNum == 1 && line.length > 0 && line[0] != null && line[0].startsWith("\uFEFF")) {
                    line[0] = line[0].substring(1);
                }
                if (line.length > limits.getMaxMappedColumns()) {
                    throw new AppException("RESULT_IMPORT_COLUMN_LIMIT_EXCEEDED",
                            "CSV row exceeds maximum allowed column count of " + limits.getMaxMappedColumns() + ".",
                            HttpStatus.BAD_REQUEST);
                }
                long recordBytes = 0;
                for (String cell : line) {
                    if (cell != null) {
                        recordBytes += cell.getBytes(StandardCharsets.UTF_8).length;
                    }
                }
                if (recordBytes > limits.getMaxCsvRecordBytes()) {
                    throw new AppException("RESULT_IMPORT_RECORD_TOO_LARGE",
                            "CSV record exceeds maximum allowed size (" + limits.getMaxCsvRecordBytes() + " bytes).",
                            HttpStatus.BAD_REQUEST);
                }
                if (rowNum < headerStartRow) {
                    continue;
                }
                if (rowNum < headerStartRow + headerRowCount) {
                    List<String> headerRow = new ArrayList<>(line.length);
                    for (String cell : line) {
                        visitedCells++;
                        checkCellText(cell);
                        checkBudget(startNs, visitedCells);
                        headerRow.add(cell == null ? "" : cell.trim());
                    }
                    rawHeaderRows.add(headerRow);
                    continue;
                }
                if (isAllBlank(line)) {
                    continue;
                }
                if (dataRows.size() >= maxRows) {
                    if (maxRows == limits.getSamplePreviewRows()) {
                        break;
                    }
                    throw new AppException("RESULT_IMPORT_ROW_LIMIT_EXCEEDED",
                            "Import exceeds maximum allowed data rows (" + limits.getMaxDataRows() + ").",
                            HttpStatus.BAD_REQUEST);
                }
                List<ParsedCell> cells = new ArrayList<>(line.length);
                for (int c = 0; c < line.length; c++) {
                    visitedCells++;
                    String raw = line[c] == null ? "" : line[c];
                    checkCellText(raw);
                    checkBudget(startNs, visitedCells);
                    String trimmed = raw.trim();
                    String type = trimmed.isEmpty() ? "BLANK" : "STRING";
                    cells.add(new ParsedCell(c, "col=" + (c + 1), raw, type, false));
                }
                dataRows.add(new ParsedDataRow(rowNum, cells));
            }
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("RESULT_IMPORT_MALFORMED",
                    "Malformed CSV content: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
        }

        if (rawHeaderRows.isEmpty()) {
            throw new AppException("RESULT_IMPORT_HEADER_MISSING", "CSV file has no header row.", HttpStatus.BAD_REQUEST);
        }
        List<String> headerPaths = buildHeaderPaths(rawHeaderRows);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        List<SheetInfo> sheets = List.of(new SheetInfo("CSV", 0, false, dataRows.size()));
        return new ParsedWorkbook(ImportFileFormat.CSV, digest, bytes.length, sheets,
                List.of(new ParsedSheet("CSV", headerPaths, rawHeaderRows, dataRows)),
                diagnostics, elapsedMs, visitedCells, bytes.length);
    }

    private ParsedWorkbook parseXlsxInternal(byte[] bytes, String digest, List<String> requestedSheets,
                                             int headerStartRow, int headerRowCount, int maxTotalDataRows,
                                             boolean inspectionOnly, long startNs) {
        long expandedBytes = preScanZip(bytes, startNs);
        List<String> diagnostics = new ArrayList<>();
        long visitedCells = 0;
        Path tempFile = null;

        double prevRatio = ZipSecureFile.getMinInflateRatio();
        long prevMaxEntry = ZipSecureFile.getMaxEntrySize();
        try {
            ZipSecureFile.setMinInflateRatio(limits.getMinInflateRatio());
            ZipSecureFile.setMaxEntrySize(limits.getMaxEntryBytes());

            tempFile = Files.createTempFile("acadlytic-res-imp-", ".xlsx");
            Files.write(tempFile, bytes);

            try (OPCPackage pkg = OPCPackage.open(tempFile.toFile(), PackageAccess.READ)) {
                XSSFReader reader = new XSSFReader(pkg);
                List<String> sharedStrings = readSharedStringsBounded(reader, startNs);
                List<WorkbookSheetRef> sheetRefs = readWorkbookSheets(reader);

                if (sheetRefs.isEmpty()) {
                    throw new AppException("RESULT_IMPORT_MALFORMED", "XLSX workbook contains no sheets.", HttpStatus.BAD_REQUEST);
                }
                if (sheetRefs.size() > limits.getMaxTotalSheets()) {
                    throw new AppException("RESULT_IMPORT_SHEET_LIMIT_EXCEEDED",
                            "Workbook exceeds maximum allowed sheet count (" + limits.getMaxTotalSheets() + ").",
                            HttpStatus.BAD_REQUEST);
                }

                List<SheetInfo> allSheets = new ArrayList<>();
                for (int i = 0; i < sheetRefs.size(); i++) {
                    WorkbookSheetRef ref = sheetRefs.get(i);
                    allSheets.add(new SheetInfo(ref.name(), i, ref.hidden(), -1));
                }

                List<WorkbookSheetRef> toParse = selectSheets(sheetRefs, requestedSheets, inspectionOnly);
                if (toParse.size() > limits.getMaxSelectedSheets()) {
                    throw new AppException("RESULT_IMPORT_SHEET_LIMIT_EXCEEDED",
                            "Selected sheets exceed maximum allowed (" + limits.getMaxSelectedSheets() + ").",
                            HttpStatus.BAD_REQUEST);
                }

                List<ParsedSheet> parsedSheets = new ArrayList<>();
                int totalDataRows = 0;
                for (WorkbookSheetRef ref : toParse) {
                    try (InputStream sheetStream = reader.getSheet(ref.relId())) {
                        SheetHandler handler = new SheetHandler(sharedStrings, headerStartRow, headerRowCount,
                                Math.max(1, maxTotalDataRows - totalDataRows), inspectionOnly, startNs, visitedCells);
                        XMLReader xmlReader = secureXmlReader();
                        xmlReader.setContentHandler(handler);
                        xmlReader.parse(new InputSource(sheetStream));
                        visitedCells = handler.visitedCells;
                        totalDataRows += handler.dataRows.size();
                        if (!inspectionOnly && totalDataRows > limits.getMaxDataRows()) {
                            throw new AppException("RESULT_IMPORT_ROW_LIMIT_EXCEEDED",
                                    "Total data rows across selected sheets exceed " + limits.getMaxDataRows() + ".",
                                    HttpStatus.BAD_REQUEST);
                        }
                        if (handler.formulaMissingCacheCount > 0) {
                            diagnostics.add("Sheet '" + ref.name() + "' has " + handler.formulaMissingCacheCount
                                    + " formula cell(s) without cached values.");
                        }
                        List<String> headerPaths = buildHeaderPaths(handler.rawHeaderRows);
                        parsedSheets.add(new ParsedSheet(ref.name(), headerPaths, handler.rawHeaderRows, handler.dataRows));
                    }
                }

                long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
                return new ParsedWorkbook(ImportFileFormat.XLSX, digest, bytes.length, allSheets,
                        parsedSheets, diagnostics, elapsedMs, visitedCells, expandedBytes);
            }
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("RESULT_IMPORT_MALFORMED",
                    "Unable to parse XLSX workbook safely: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
        } finally {
            ZipSecureFile.setMinInflateRatio(prevRatio);
            ZipSecureFile.setMaxEntrySize(prevMaxEntry);
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private long preScanZip(byte[] bytes, long startNs) {
        long totalExpanded = 0;
        int entries = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                checkBudget(startNs, 0);
                entries++;
                if (entries > limits.getMaxZipEntries()) {
                    throw new AppException("RESULT_IMPORT_ZIP_ENTRIES_EXCEEDED",
                            "XLSX archive exceeds maximum allowed ZIP entries (" + limits.getMaxZipEntries() + ").",
                            HttpStatus.BAD_REQUEST);
                }
                String name = entry.getName() == null ? "" : entry.getName().toLowerCase(Locale.ROOT);
                if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                    throw new AppException("RESULT_IMPORT_UNSAFE_ARCHIVE",
                            "Unsafe ZIP entry path detected.", HttpStatus.BAD_REQUEST);
                }
                if (name.contains("vbaproject.bin") || name.endsWith(".bin") && name.contains("vba")) {
                    throw new AppException("RESULT_IMPORT_MACROS_REJECTED",
                            "Macro-enabled workbooks are not permitted.", HttpStatus.BAD_REQUEST);
                }
                long entryBytes = 0;
                int read;
                StringBuilder relsBuf = name.endsWith(".rels") ? new StringBuilder() : null;
                while ((read = zis.read(buffer)) != -1) {
                    entryBytes += read;
                    totalExpanded += read;
                    if (entryBytes > limits.getMaxEntryBytes()) {
                        throw new AppException("RESULT_IMPORT_ENTRY_SIZE_EXCEEDED",
                                "XLSX archive entry exceeds maximum expanded size (" + limits.getMaxEntryBytes() + " bytes).",
                                HttpStatus.BAD_REQUEST);
                    }
                    if (totalExpanded > limits.getMaxExpandedBytes()) {
                        throw new AppException("RESULT_IMPORT_EXPANDED_SIZE_EXCEEDED",
                                "XLSX archive exceeds maximum aggregate expanded size (" + limits.getMaxExpandedBytes() + " bytes).",
                                HttpStatus.BAD_REQUEST);
                    }
                    if (relsBuf != null) {
                        relsBuf.append(new String(buffer, 0, read, StandardCharsets.UTF_8));
                    }
                }
                if (relsBuf != null) {
                    String rels = relsBuf.toString();
                    if (rels.contains("TargetMode=\"External\"") || rels.contains("TargetMode='External'")) {
                        throw new AppException("RESULT_IMPORT_EXTERNAL_LINKS_REJECTED",
                                "External workbook relationships are not permitted.", HttpStatus.BAD_REQUEST);
                    }
                }
                long compressed = entry.getCompressedSize();
                if (compressed > 0 && entryBytes > 65536 && ((double) compressed / entryBytes) < limits.getMinInflateRatio()) {
                    throw new AppException("RESULT_IMPORT_COMPRESSION_RATIO_EXCEEDED",
                            "XLSX archive entry exceeds maximum allowed compression ratio.",
                            HttpStatus.BAD_REQUEST);
                }
            }
            return totalExpanded;
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("RESULT_IMPORT_MALFORMED",
                    "Invalid or corrupted XLSX ZIP archive.", HttpStatus.BAD_REQUEST);
        }
    }

    private List<String> readSharedStringsBounded(XSSFReader reader, long startNs) throws Exception {
        List<String> strings = new ArrayList<>();
        try (InputStream ss = reader.getSharedStringsData()) {
            if (ss == null) {
                return strings;
            }
            XMLReader xmlReader = secureXmlReader();
            xmlReader.setContentHandler(new DefaultHandler() {
                private final StringBuilder currentText = new StringBuilder();
                private boolean inT;
                private long totalBytes;

                @Override
                public void startElement(String uri, String localName, String qName, Attributes attributes) {
                    if ("t".equals(localName) || "t".equals(qName)) {
                        inT = true;
                        currentText.setLength(0);
                    }
                }

                @Override
                public void characters(char[] ch, int start, int length) {
                    if (inT) {
                        if (currentText.length() + length > limits.getMaxCellTextBytes()) {
                            throw new AppException("RESULT_IMPORT_CELL_TOO_LARGE",
                                    "Shared string exceeds maximum cell text length.", HttpStatus.BAD_REQUEST);
                        }
                        currentText.append(ch, start, length);
                    }
                }

                @Override
                public void endElement(String uri, String localName, String qName) {
                    if ("t".equals(localName) || "t".equals(qName)) {
                        inT = false;
                    } else if ("si".equals(localName) || "si".equals(qName)) {
                        checkBudget(startNs, 0);
                        if (strings.size() >= limits.getMaxSharedStrings()) {
                            throw new AppException("RESULT_IMPORT_SHARED_STRINGS_EXCEEDED",
                                    "Workbook exceeds maximum shared strings count.", HttpStatus.BAD_REQUEST);
                        }
                        String val = currentText.toString();
                        totalBytes += val.getBytes(StandardCharsets.UTF_8).length;
                        if (totalBytes > limits.getMaxSharedStringsBytes()) {
                            throw new AppException("RESULT_IMPORT_SHARED_STRINGS_EXCEEDED",
                                    "Workbook exceeds maximum shared strings byte budget.", HttpStatus.BAD_REQUEST);
                        }
                        strings.add(val);
                        currentText.setLength(0);
                    }
                }
            });
            xmlReader.parse(new InputSource(ss));
        } catch (AppException ex) {
            throw ex;
        } catch (org.apache.poi.openxml4j.exceptions.InvalidFormatException ignored) {
            // No sharedStrings.xml part (inline strings only)
        }
        return strings;
    }

    private List<WorkbookSheetRef> readWorkbookSheets(XSSFReader reader) throws Exception {
        List<WorkbookSheetRef> refs = new ArrayList<>();
        try (InputStream wb = reader.getWorkbookData()) {
            XMLReader xmlReader = secureXmlReader();
            xmlReader.setContentHandler(new DefaultHandler() {
                @Override
                public void startElement(String uri, String localName, String qName, Attributes attributes) {
                    if ("sheet".equals(localName) || "sheet".equals(qName)) {
                        String name = attributes.getValue("name");
                        String state = attributes.getValue("state");
                        String relId = attributes.getValue("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id");
                        if (relId == null) {
                            relId = attributes.getValue("r:id");
                        }
                        boolean hidden = "hidden".equalsIgnoreCase(state) || "veryHidden".equalsIgnoreCase(state);
                        if (name != null && relId != null) {
                            refs.add(new WorkbookSheetRef(name, relId, hidden));
                        }
                    }
                }
            });
            xmlReader.parse(new InputSource(wb));
        }
        return refs;
    }

    private List<WorkbookSheetRef> selectSheets(List<WorkbookSheetRef> all, List<String> requested, boolean inspectionOnly) {
        if (inspectionOnly || requested == null || requested.isEmpty()) {
            for (WorkbookSheetRef ref : all) {
                if (!ref.hidden()) {
                    return List.of(ref);
                }
            }
            throw new AppException("RESULT_IMPORT_NO_VISIBLE_SHEETS",
                    "Workbook has no visible worksheets.", HttpStatus.BAD_REQUEST);
        }
        Map<String, WorkbookSheetRef> byName = new LinkedHashMap<>();
        for (WorkbookSheetRef ref : all) {
            byName.put(ref.name(), ref);
        }
        List<WorkbookSheetRef> selected = new ArrayList<>();
        for (String req : requested) {
            WorkbookSheetRef found = byName.get(req);
            if (found == null) {
                throw new AppException("RESULT_IMPORT_SHEET_NOT_FOUND",
                        "Selected sheet '" + req + "' does not exist in the workbook.", HttpStatus.BAD_REQUEST);
            }
            if (found.hidden()) {
                throw new AppException("RESULT_IMPORT_HIDDEN_SHEET_REJECTED",
                        "Hidden worksheet '" + req + "' cannot be silently ingested.", HttpStatus.BAD_REQUEST);
            }
            selected.add(found);
        }
        return selected;
    }

    private final class SheetHandler extends DefaultHandler {
        private final List<String> sharedStrings;
        private final int headerStartRow;
        private final int headerRowCount;
        private final int maxDataRows;
        private final boolean inspectionOnly;
        private final long startNs;
        private long visitedCells;

        private final List<List<String>> rawHeaderRows = new ArrayList<>();
        private final List<ParsedDataRow> dataRows = new ArrayList<>();
        private int formulaMissingCacheCount;

        private int currentRowNum;
        private List<ParsedCell> currentCells;
        private int currentColIndex;
        private String currentColRef;
        private String currentCellTypeAttr;
        private boolean hasFormula;
        private boolean inValue;
        private boolean inInlineStr;
        private final StringBuilder valueBuffer = new StringBuilder();
        private boolean stopParsing;

        SheetHandler(List<String> sharedStrings, int headerStartRow, int headerRowCount,
                     int maxDataRows, boolean inspectionOnly, long startNs, long visitedCells) {
            this.sharedStrings = sharedStrings;
            this.headerStartRow = headerStartRow;
            this.headerRowCount = headerRowCount;
            this.maxDataRows = maxDataRows;
            this.inspectionOnly = inspectionOnly;
            this.startNs = startNs;
            this.visitedCells = visitedCells;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            if (stopParsing) return;
            String tag = localName.isEmpty() ? qName : localName;
            switch (tag) {
                case "row" -> {
                    String r = attributes.getValue("r");
                    currentRowNum = r != null ? Integer.parseInt(r) : currentRowNum + 1;
                    currentCells = new ArrayList<>();
                }
                case "c" -> {
                    visitedCells++;
                    checkBudget(startNs, visitedCells);
                    String ref = attributes.getValue("r");
                    currentColRef = ref != null ? ref : String.valueOf(currentCells.size() + 1);
                    currentColIndex = ref != null ? new CellReference(ref).getCol() : currentCells.size();
                    if (currentColIndex >= limits.getMaxMappedColumns()) {
                        throw new AppException("RESULT_IMPORT_COLUMN_LIMIT_EXCEEDED",
                                "Worksheet exceeds maximum allowed columns (" + limits.getMaxMappedColumns() + ").",
                                HttpStatus.BAD_REQUEST);
                    }
                    currentCellTypeAttr = attributes.getValue("t");
                    hasFormula = false;
                    valueBuffer.setLength(0);
                }
                case "f" -> hasFormula = true;
                case "v" -> inValue = true;
                case "is" -> inInlineStr = true;
                default -> {}
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (stopParsing) return;
            if (inValue || inInlineStr) {
                if (valueBuffer.length() + length > limits.getMaxCellTextBytes()) {
                    throw new AppException("RESULT_IMPORT_CELL_TOO_LARGE",
                            "Cell text exceeds maximum allowed length.", HttpStatus.BAD_REQUEST);
                }
                valueBuffer.append(ch, start, length);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (stopParsing) return;
            String tag = localName.isEmpty() ? qName : localName;
            switch (tag) {
                case "v" -> inValue = false;
                case "is" -> inInlineStr = false;
                case "c" -> {
                    String raw = valueBuffer.toString();
                    String resolvedToken = raw;
                    String cellType;
                    boolean numericCell = false;

                    if (hasFormula) {
                        if ("e".equals(currentCellTypeAttr)) {
                            cellType = "ERROR";
                            resolvedToken = raw;
                        } else if (raw.isEmpty()) {
                            cellType = "FORMULA_MISSING_CACHE";
                            formulaMissingCacheCount++;
                            resolvedToken = "";
                        } else {
                            cellType = "FORMULA_CACHED";
                            if ("s".equals(currentCellTypeAttr)) {
                                int idx = Integer.parseInt(raw.trim());
                                resolvedToken = idx >= 0 && idx < sharedStrings.size() ? sharedStrings.get(idx) : "";
                            }
                        }
                    } else if ("s".equals(currentCellTypeAttr)) {
                        int idx = raw.isEmpty() ? -1 : Integer.parseInt(raw.trim());
                        resolvedToken = idx >= 0 && idx < sharedStrings.size() ? sharedStrings.get(idx) : "";
                        cellType = resolvedToken.trim().isEmpty() ? "BLANK" : "STRING";
                    } else if ("inlineStr".equals(currentCellTypeAttr) || "str".equals(currentCellTypeAttr)) {
                        cellType = raw.trim().isEmpty() ? "BLANK" : "STRING";
                    } else if ("b".equals(currentCellTypeAttr)) {
                        cellType = "BOOLEAN";
                    } else if ("e".equals(currentCellTypeAttr)) {
                        cellType = "ERROR";
                    } else {
                        if (raw.trim().isEmpty()) {
                            cellType = "BLANK";
                        } else {
                            cellType = "NUMERIC";
                            numericCell = true;
                        }
                    }

                    checkCellText(resolvedToken);
                    while (currentCells.size() < currentColIndex) {
                        int idx = currentCells.size();
                        currentCells.add(new ParsedCell(idx, CellReference.convertNumToColString(idx), "", "BLANK", false));
                    }
                    currentCells.add(new ParsedCell(currentColIndex, currentColRef, resolvedToken, cellType, numericCell));
                }
                case "row" -> {
                    if (currentRowNum < headerStartRow) {
                        return;
                    }
                    if (currentRowNum < headerStartRow + headerRowCount) {
                        List<String> headerRow = new ArrayList<>(currentCells.size());
                        for (ParsedCell c : currentCells) {
                            headerRow.add(c.rawToken().trim());
                        }
                        rawHeaderRows.add(headerRow);
                        return;
                    }
                    boolean allBlank = currentCells.stream().allMatch(c -> c.rawToken().trim().isEmpty());
                    if (allBlank) {
                        return;
                    }
                    if (dataRows.size() >= maxDataRows) {
                        if (inspectionOnly) {
                            stopParsing = true;
                            return;
                        }
                        throw new AppException("RESULT_IMPORT_ROW_LIMIT_EXCEEDED",
                                "Worksheet exceeds maximum allowed data rows (" + limits.getMaxDataRows() + ").",
                                HttpStatus.BAD_REQUEST);
                    }
                    dataRows.add(new ParsedDataRow(currentRowNum, currentCells));
                }
                default -> {}
            }
        }
    }

    private static List<String> buildHeaderPaths(List<List<String>> rawHeaderRows) {
        if (rawHeaderRows.isEmpty()) {
            return List.of();
        }
        int maxCols = rawHeaderRows.stream().mapToInt(List::size).max().orElse(0);
        // Forward-fill grouped parent headers on rows above the leaf header row
        List<List<String>> filled = new ArrayList<>();
        for (int r = 0; r < rawHeaderRows.size(); r++) {
            List<String> src = rawHeaderRows.get(r);
            List<String> row = new ArrayList<>(maxCols);
            String lastNonEmpty = "";
            boolean isLeafRow = (r == rawHeaderRows.size() - 1);
            for (int c = 0; c < maxCols; c++) {
                String val = c < src.size() ? src.get(c).trim() : "";
                if (!isLeafRow) {
                    if (!val.isEmpty()) {
                        lastNonEmpty = val;
                    } else {
                        val = lastNonEmpty;
                    }
                }
                row.add(val);
            }
            filled.add(row);
        }

        List<String> paths = new ArrayList<>(maxCols);
        for (int c = 0; c < maxCols; c++) {
            List<String> parts = new ArrayList<>();
            for (List<String> row : filled) {
                String part = row.get(c);
                if (!part.isEmpty() && (parts.isEmpty() || !parts.getLast().equals(part))) {
                    parts.add(part);
                }
            }
            paths.add(String.join(" > ", parts));
        }
        return paths;
    }

    private static XMLReader secureXmlReader() throws Exception {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setXIncludeAware(false);
        var parser = factory.newSAXParser();
        try {
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (Exception ignored) {
            // Some SAX implementations reject ACCESS_EXTERNAL_* when disallow-doctype-decl is already set
        }
        return parser.getXMLReader();
    }

    private void checkBudget(long startNs, long visitedCells) {
        if (Thread.currentThread().isInterrupted()) {
            throw new AppException("RESULT_IMPORT_CANCELLED",
                    "Spreadsheet parsing was cancelled.", HttpStatus.BAD_REQUEST);
        }
        if (visitedCells > limits.getMaxVisitedCells()) {
            throw new AppException("RESULT_IMPORT_CELL_LIMIT_EXCEEDED",
                    "Workbook exceeds maximum visited cells budget (" + limits.getMaxVisitedCells() + ").",
                    HttpStatus.BAD_REQUEST);
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        if (elapsedMs > limits.getMaxParseDurationMs()) {
            throw new AppException("RESULT_IMPORT_PARSE_TIMEOUT",
                    "Spreadsheet parsing exceeded wall-clock budget (" + limits.getMaxParseDurationMs() + " ms).",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void checkCellText(String text) {
        if (text != null && text.getBytes(StandardCharsets.UTF_8).length > limits.getMaxCellTextBytes()) {
            throw new AppException("RESULT_IMPORT_CELL_TOO_LARGE",
                    "Cell text exceeds maximum allowed size (" + limits.getMaxCellTextBytes() + " bytes).",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static boolean isAllBlank(String[] line) {
        for (String cell : line) {
            if (cell != null && !cell.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) return false;
        }
        return true;
    }

    private record WorkbookSheetRef(String name, String relId, boolean hidden) {}
}
