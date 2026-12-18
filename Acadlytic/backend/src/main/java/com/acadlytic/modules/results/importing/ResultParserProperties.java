package com.acadlytic.modules.results.importing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configurable DV-06-05 parser resource bounds for Module 7.5 Bulk Result Import.
 */
@Component
@ConfigurationProperties(prefix = "app.results.import.parser")
public class ResultParserProperties {
    private long maxUploadBytes = 5L * 1024 * 1024;
    private int maxDataRows = 2000;
    private int maxSelectedSheets = 4;
    private int maxTotalSheets = 32;
    private int maxHeaderRowsPerSheet = 3;
    private int maxMappedColumns = 256;
    private long maxVisitedCells = 100_000L;
    private int maxZipEntries = 512;
    private long maxExpandedBytes = 64L * 1024 * 1024;
    private long maxEntryBytes = 16L * 1024 * 1024;
    private double minInflateRatio = 0.01d;
    private int maxCellTextBytes = 8 * 1024;
    private int maxCsvRecordBytes = 64 * 1024;
    private int maxCsvMultilineLines = 10;
    private int maxSharedStrings = 100_000;
    private long maxSharedStringsBytes = 16L * 1024 * 1024;
    private long maxParseDurationMs = 15_000L;
    private int maxConcurrentPerCollege = 1;
    private int maxConcurrentPerInstance = 2;
    private int samplePreviewRows = 10;

    public long getMaxUploadBytes() { return maxUploadBytes; }
    public void setMaxUploadBytes(long maxUploadBytes) { this.maxUploadBytes = maxUploadBytes; }
    public int getMaxDataRows() { return maxDataRows; }
    public void setMaxDataRows(int maxDataRows) { this.maxDataRows = maxDataRows; }
    public int getMaxSelectedSheets() { return maxSelectedSheets; }
    public void setMaxSelectedSheets(int maxSelectedSheets) { this.maxSelectedSheets = maxSelectedSheets; }
    public int getMaxTotalSheets() { return maxTotalSheets; }
    public void setMaxTotalSheets(int maxTotalSheets) { this.maxTotalSheets = maxTotalSheets; }
    public int getMaxHeaderRowsPerSheet() { return maxHeaderRowsPerSheet; }
    public void setMaxHeaderRowsPerSheet(int maxHeaderRowsPerSheet) { this.maxHeaderRowsPerSheet = maxHeaderRowsPerSheet; }
    public int getMaxMappedColumns() { return maxMappedColumns; }
    public void setMaxMappedColumns(int maxMappedColumns) { this.maxMappedColumns = maxMappedColumns; }
    public long getMaxVisitedCells() { return maxVisitedCells; }
    public void setMaxVisitedCells(long maxVisitedCells) { this.maxVisitedCells = maxVisitedCells; }
    public int getMaxZipEntries() { return maxZipEntries; }
    public void setMaxZipEntries(int maxZipEntries) { this.maxZipEntries = maxZipEntries; }
    public long getMaxExpandedBytes() { return maxExpandedBytes; }
    public void setMaxExpandedBytes(long maxExpandedBytes) { this.maxExpandedBytes = maxExpandedBytes; }
    public long getMaxEntryBytes() { return maxEntryBytes; }
    public void setMaxEntryBytes(long maxEntryBytes) { this.maxEntryBytes = maxEntryBytes; }
    public double getMinInflateRatio() { return minInflateRatio; }
    public void setMinInflateRatio(double minInflateRatio) { this.minInflateRatio = minInflateRatio; }
    public int getMaxCellTextBytes() { return maxCellTextBytes; }
    public void setMaxCellTextBytes(int maxCellTextBytes) { this.maxCellTextBytes = maxCellTextBytes; }
    public int getMaxCsvRecordBytes() { return maxCsvRecordBytes; }
    public void setMaxCsvRecordBytes(int maxCsvRecordBytes) { this.maxCsvRecordBytes = maxCsvRecordBytes; }
    public int getMaxCsvMultilineLines() { return maxCsvMultilineLines; }
    public void setMaxCsvMultilineLines(int maxCsvMultilineLines) { this.maxCsvMultilineLines = maxCsvMultilineLines; }
    public int getMaxSharedStrings() { return maxSharedStrings; }
    public void setMaxSharedStrings(int maxSharedStrings) { this.maxSharedStrings = maxSharedStrings; }
    public long getMaxSharedStringsBytes() { return maxSharedStringsBytes; }
    public void setMaxSharedStringsBytes(long maxSharedStringsBytes) { this.maxSharedStringsBytes = maxSharedStringsBytes; }
    public long getMaxParseDurationMs() { return maxParseDurationMs; }
    public void setMaxParseDurationMs(long maxParseDurationMs) { this.maxParseDurationMs = maxParseDurationMs; }
    public int getMaxConcurrentPerCollege() { return maxConcurrentPerCollege; }
    public void setMaxConcurrentPerCollege(int maxConcurrentPerCollege) { this.maxConcurrentPerCollege = maxConcurrentPerCollege; }
    public int getMaxConcurrentPerInstance() { return maxConcurrentPerInstance; }
    public void setMaxConcurrentPerInstance(int maxConcurrentPerInstance) { this.maxConcurrentPerInstance = maxConcurrentPerInstance; }
    public int getSamplePreviewRows() { return samplePreviewRows; }
    public void setSamplePreviewRows(int samplePreviewRows) { this.samplePreviewRows = samplePreviewRows; }
}
