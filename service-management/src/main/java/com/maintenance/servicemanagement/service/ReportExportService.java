package com.maintenance.servicemanagement.service;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportExportService {

    private static final String REPORT_TITLE = "FixIt Maintenance & Service Request Report";
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AnalyticsService analyticsService;

    public ReportExportService(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(LocalDate startDate, LocalDate endDate) {
        AnalyticsService.DateRange range = analyticsService.resolveDateRange(startDate, endDate);
        Map<String, Object> overview = analyticsService.getOverview(startDate, endDate);
        List<ServiceRequest> requests = analyticsService.loadFilteredRequests(range);

        StringBuilder sb = new StringBuilder();
        sb.append(csvRow("Report Title", REPORT_TITLE)).append('\n');
        sb.append(csvRow("Generated At", LocalDateTime.now().format(TS_FMT))).append('\n');
        sb.append(csvRow("Date Range", range.label())).append('\n');
        sb.append(csvRow("Total Requests", overview.get("totalRequests"))).append('\n');
        sb.append(csvRow("Open Requests", overview.get("openRequests"))).append('\n');
        sb.append(csvRow("Completed Requests", overview.get("completedRequests"))).append('\n');
        sb.append('\n');
        sb.append(csvRow(
                "ID", "Title", "Description", "Category", "Predicted Category",
                "Location", "Location Type", "Priority", "Suggested Priority",
                "Status", "Technician", "AI Overridden", "Created At", "Resolved At"
        )).append('\n');

        for (ServiceRequest r : requests) {
            sb.append(csvRow(
                    r.getId(),
                    r.getTitle(),
                    r.getDescription(),
                    r.getCategory() != null ? r.getCategory() : "Uncategorized",
                    r.getPredictedCategory() != null ? r.getPredictedCategory() : "",
                    r.getLocation(),
                    r.getLocationType() != null ? r.getLocationType() : "",
                    r.getPriority() != null ? r.getPriority() : "",
                    r.getSuggestedPriority() != null ? r.getSuggestedPriority() : "",
                    r.getStatus() != null ? r.getStatus() : "",
                    r.getTechnician() != null ? r.getTechnician().getName() : "Unassigned",
                    r.isAiOverridden() ? "Yes" : "No",
                    r.getCreatedAt() != null ? r.getCreatedAt().format(TS_FMT) : "",
                    r.getResolvedAt() != null ? r.getResolvedAt().format(TS_FMT) : ""
            )).append('\n');
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] exportExcel(LocalDate startDate, LocalDate endDate) throws IOException {
        AnalyticsService.DateRange range = analyticsService.resolveDateRange(startDate, endDate);
        Map<String, Object> overview = analyticsService.getOverview(startDate, endDate);
        List<Map<String, Object>> byCategory = analyticsService.getRequestsByCategory(startDate, endDate);
        List<Map<String, Object>> byPriority = analyticsService.getRequestsByPriority(startDate, endDate);
        List<Map<String, Object>> techPerf = analyticsService.getTechnicianPerformance(startDate, endDate);
        List<ServiceRequest> requests = analyticsService.loadFilteredRequests(range);

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            headerStyle.setFont(boldFont);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Sheet 1: Summary
            Sheet summary = workbook.createSheet("Summary");
            int rowIdx = 0;
            rowIdx = writeKeyVal(summary, rowIdx, "Report Title", REPORT_TITLE, headerStyle);
            rowIdx = writeKeyVal(summary, rowIdx, "Generated At", LocalDateTime.now().format(TS_FMT), null);
            rowIdx = writeKeyVal(summary, rowIdx, "Date Range", range.label(), null);
            rowIdx++;
            rowIdx = writeHeaderRow(summary, rowIdx, headerStyle, "Metric", "Value");
            for (Map.Entry<String, Object> e : overview.entrySet()) {
                if (!"dateRange".equals(e.getKey())) {
                    rowIdx = writeKeyVal(summary, rowIdx, e.getKey(), e.getValue(), null);
                }
            }
            summary.autoSizeColumn(0);
            summary.autoSizeColumn(1);

            // Sheet 2: Distributions
            Sheet dist = workbook.createSheet("Distributions");
            int dRow = 0;
            dRow = writeHeaderRow(dist, dRow, headerStyle, "Category", "Count");
            for (Map<String, Object> item : byCategory) {
                dRow = writeKeyVal(dist, dRow, String.valueOf(item.get("label")), item.get("count"), null);
            }
            dRow++;
            dRow = writeHeaderRow(dist, dRow, headerStyle, "Priority", "Count");
            for (Map<String, Object> item : byPriority) {
                dRow = writeKeyVal(dist, dRow, String.valueOf(item.get("label")), item.get("count"), null);
            }
            dist.autoSizeColumn(0);
            dist.autoSizeColumn(1);

            // Sheet 3: Technicians
            Sheet techSheet = workbook.createSheet("Technicians");
            int tRow = writeHeaderRow(techSheet, 0, headerStyle,
                    "ID", "Name", "Specialization", "Availability", "Total Assigned",
                    "Active Workload", "Pending", "Completed", "Avg Resolution (hrs)");
            for (Map<String, Object> tp : techPerf) {
                Row r = techSheet.createRow(tRow++);
                r.createCell(0).setCellValue(String.valueOf(tp.get("technicianId")));
                r.createCell(1).setCellValue(String.valueOf(tp.get("technicianName")));
                r.createCell(2).setCellValue(String.valueOf(tp.get("specialization")));
                r.createCell(3).setCellValue(String.valueOf(tp.get("availability")));
                r.createCell(4).setCellValue(asLong(tp.get("totalAssigned")));
                r.createCell(5).setCellValue(asLong(tp.get("activeWorkload")));
                r.createCell(6).setCellValue(asLong(tp.get("pendingCount")));
                r.createCell(7).setCellValue(asLong(tp.get("completedCount")));
                Object avg = tp.get("averageResolutionHours");
                r.createCell(8).setCellValue(avg != null ? avg.toString() : "Insufficient data");
            }
            for (int c = 0; c <= 8; c++) techSheet.autoSizeColumn(c);

            // Sheet 4: Service Requests
            Sheet reqSheet = workbook.createSheet("Service Requests");
            int rRow = writeHeaderRow(reqSheet, 0, headerStyle,
                    "ID", "Title", "Description", "Category", "Predicted Category",
                    "Location", "Priority", "Suggested Priority", "Status",
                    "Technician", "AI Overridden", "Created At", "Resolved At");
            for (ServiceRequest sr : requests) {
                Row r = reqSheet.createRow(rRow++);
                r.createCell(0).setCellValue(sr.getId());
                r.createCell(1).setCellValue(safeStr(sr.getTitle()));
                r.createCell(2).setCellValue(safeStr(sr.getDescription()));
                r.createCell(3).setCellValue(sr.getCategory() != null ? sr.getCategory() : "Uncategorized");
                r.createCell(4).setCellValue(safeStr(sr.getPredictedCategory()));
                r.createCell(5).setCellValue(safeStr(sr.getLocation()));
                r.createCell(6).setCellValue(safeStr(sr.getPriority()));
                r.createCell(7).setCellValue(safeStr(sr.getSuggestedPriority()));
                r.createCell(8).setCellValue(safeStr(sr.getStatus()));
                r.createCell(9).setCellValue(sr.getTechnician() != null ? sr.getTechnician().getName() : "Unassigned");
                r.createCell(10).setCellValue(sr.isAiOverridden() ? "Yes" : "No");
                r.createCell(11).setCellValue(sr.getCreatedAt() != null ? sr.getCreatedAt().format(TS_FMT) : "");
                r.createCell(12).setCellValue(sr.getResolvedAt() != null ? sr.getResolvedAt().format(TS_FMT) : "");
            }
            for (int c = 0; c <= 12; c++) reqSheet.autoSizeColumn(c);

            workbook.write(out);
            return out.toByteArray();
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(LocalDate startDate, LocalDate endDate) {
        AnalyticsService.DateRange range = analyticsService.resolveDateRange(startDate, endDate);
        Map<String, Object> overview = analyticsService.getOverview(startDate, endDate);
        List<Map<String, Object>> byCategory = analyticsService.getRequestsByCategory(startDate, endDate);
        List<Map<String, Object>> byPriority = analyticsService.getRequestsByPriority(startDate, endDate);
        List<Map<String, Object>> techPerf = analyticsService.getTechnicianPerformance(startDate, endDate);
        List<ServiceRequest> requests = analyticsService.loadFilteredRequests(range);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(23, 36, 58));
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(100, 113, 135));
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, new Color(36, 84, 166));
        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(38, 50, 71));

        Paragraph title = new Paragraph(REPORT_TITLE, titleFont);
        title.setSpacingAfter(4);
        doc.add(title);
        doc.add(new Paragraph("Generated: " + LocalDateTime.now().format(TS_FMT)
                + "   |   Date Range: " + range.label(), subFont));
        doc.add(Chunk.NEWLINE);

        // KPI Summary Table
        doc.add(sectionHeading("1. Service Request Statistics", sectionFont));
        PdfPTable kpiTable = new PdfPTable(4);
        kpiTable.setWidthPercentage(100);
        kpiTable.setSpacingAfter(12);
        addHeaderCells(kpiTable, headerFont, "Metric", "Value", "Metric", "Value");
        addPdfRow(kpiTable, cellFont, "Total Requests", String.valueOf(overview.get("totalRequests")),
                "Total Technicians", String.valueOf(overview.get("totalTechnicians")));
        addPdfRow(kpiTable, cellFont, "Pending", String.valueOf(overview.get("pendingRequests")),
                "Available Techs", String.valueOf(overview.get("availableTechnicians")));
        addPdfRow(kpiTable, cellFont, "In Progress", String.valueOf(overview.get("inProgressRequests")),
                "High Priority", String.valueOf(overview.get("highPriorityRequests")));
        addPdfRow(kpiTable, cellFont, "Completed", String.valueOf(overview.get("completedRequests")),
                "Critical Priority", String.valueOf(overview.get("criticalPriorityRequests")));
        doc.add(kpiTable);

        // Category Distribution
        doc.add(sectionHeading("2. Category Distribution", sectionFont));
        PdfPTable catTable = new PdfPTable(2);
        catTable.setWidthPercentage(60);
        catTable.setHorizontalAlignment(Element.ALIGN_LEFT);
        catTable.setSpacingAfter(12);
        addHeaderCells(catTable, headerFont, "Category", "Count");
        if (byCategory.isEmpty()) {
            addPdfRow(catTable, cellFont, "No records", "0");
        } else {
            for (Map<String, Object> item : byCategory) {
                addPdfRow(catTable, cellFont, String.valueOf(item.get("label")), String.valueOf(item.get("count")));
            }
        }
        doc.add(catTable);

        // Priority Distribution
        doc.add(sectionHeading("3. Priority Distribution", sectionFont));
        PdfPTable priTable = new PdfPTable(2);
        priTable.setWidthPercentage(60);
        priTable.setHorizontalAlignment(Element.ALIGN_LEFT);
        priTable.setSpacingAfter(12);
        addHeaderCells(priTable, headerFont, "Priority", "Count");
        for (Map<String, Object> item : byPriority) {
            addPdfRow(priTable, cellFont, String.valueOf(item.get("label")), String.valueOf(item.get("count")));
        }
        doc.add(priTable);

        // Technician Summary
        doc.add(sectionHeading("4. Technician Assignment Summary", sectionFont));
        PdfPTable techTable = new PdfPTable(5);
        techTable.setWidthPercentage(100);
        techTable.setSpacingAfter(12);
        addHeaderCells(techTable, headerFont, "Technician", "Specialization", "Availability", "Active", "Completed");
        if (techPerf.isEmpty()) {
            addPdfRow(techTable, cellFont, "No technicians", "-", "-", "0", "0");
        } else {
            for (Map<String, Object> tp : techPerf) {
                addPdfRow(techTable, cellFont,
                        String.valueOf(tp.get("technicianName")),
                        String.valueOf(tp.get("specialization")),
                        String.valueOf(tp.get("availability")),
                        String.valueOf(tp.get("activeWorkload")),
                        String.valueOf(tp.get("completedCount")));
            }
        }
        doc.add(techTable);

        // Requests List
        doc.add(sectionHeading("5. Service Requests (" + requests.size() + ")", sectionFont));
        PdfPTable reqTable = new PdfPTable(new float[]{0.7f, 2.5f, 1.4f, 1.1f, 1.3f, 1.8f});
        reqTable.setWidthPercentage(100);
        addHeaderCells(reqTable, headerFont, "ID", "Title", "Category", "Priority", "Status", "Technician");
        if (requests.isEmpty()) {
            addPdfRow(reqTable, cellFont, "-", "No service requests in selected range", "-", "-", "-", "-");
        } else {
            for (ServiceRequest sr : requests) {
                addPdfRow(reqTable, cellFont,
                        "#" + sr.getId(),
                        safeStr(sr.getTitle()),
                        sr.getCategory() != null ? sr.getCategory() : "Uncategorized",
                        safeStr(sr.getPriority()),
                        safeStr(sr.getStatus()),
                        sr.getTechnician() != null ? sr.getTechnician().getName() : "Unassigned");
            }
        }
        doc.add(reqTable);

        doc.close();
        return out.toByteArray();
    }

    private Paragraph sectionHeading(String text, Font font) {
        Paragraph p = new Paragraph(text, font);
        p.setSpacingBefore(6);
        p.setSpacingAfter(6);
        return p;
    }

    private void addHeaderCells(PdfPTable table, Font font, String... headers) {
        Color bg = new Color(23, 36, 58);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, font));
            cell.setBackgroundColor(bg);
            cell.setPadding(6);
            cell.setBorderColor(new Color(203, 213, 225));
            table.addCell(cell);
        }
    }

    private void addPdfRow(PdfPTable table, Font font, String... values) {
        for (String v : values) {
            PdfPCell cell = new PdfPCell(new Phrase(v != null ? v : "", font));
            cell.setPadding(5);
            cell.setBorderColor(new Color(226, 232, 240));
            table.addCell(cell);
        }
    }

    private int writeHeaderRow(Sheet sheet, int rowIdx, CellStyle style, String... headers) {
        Row row = sheet.createRow(rowIdx);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
        return rowIdx + 1;
    }

    private int writeKeyVal(Sheet sheet, int rowIdx, String key, Object val, CellStyle keyStyle) {
        Row row = sheet.createRow(rowIdx);
        Cell kCell = row.createCell(0);
        kCell.setCellValue(key);
        if (keyStyle != null) kCell.setCellStyle(keyStyle);
        Cell vCell = row.createCell(1);
        if (val instanceof Number num) {
            vCell.setCellValue(num.doubleValue());
        } else {
            vCell.setCellValue(val != null ? String.valueOf(val) : "");
        }
        return rowIdx + 1;
    }

    private String csvRow(Object... values) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) line.append(',');
            line.append(escapeCsv(values[i]));
        }
        return line.toString();
    }

    private String escapeCsv(Object raw) {
        String text = raw != null ? String.valueOf(raw) : "";
        // Neutralize spreadsheet formula injection
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private String safeStr(String s) {
        return s != null ? s : "";
    }

    private long asLong(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }
}
