package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.CompareResult.FactorScore;
import com.amilingo.platform.module.career.offer.engine.CompareResult.OfferResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.PeriodResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Risk;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngine;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Writes a comparison to a minimal Office Open XML workbook (.xlsx) using only the JDK. */
@Component
public class OfferExcelExporter {

    public byte[] export(String title, Comparison c) {
        Map<String, List<List<Object>>> sheets = new LinkedHashMap<>();
        sheets.put("Summary", summary(title, c));
        sheets.put("Income", income(c));
        sheets.put("Scores", scores(c));
        sheets.put("Risks and missing", risks(c));
        sheets.put("Calculation steps", steps(c));
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ZipOutputStream zip = new ZipOutputStream(bytes)) {
            StringBuilder types = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
            StringBuilder workbook = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
            StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
            int i = 1;
            for (var sheet : sheets.entrySet()) {
                types.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
                workbook.append("<sheet name=\"").append(esc(sheet.getKey())).append("\" sheetId=\"").append(i).append("\" r:id=\"rId").append(i).append("\"/>");
                rels.append("<Relationship Id=\"rId").append(i)
                        .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                        .append(i).append(".xml\"/>");
                put(zip, "xl/worksheets/sheet" + i + ".xml", sheet(sheet.getValue()));
                i++;
            }
            put(zip, "[Content_Types].xml", types.append("</Types>").toString());
            put(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/workbook.xml", workbook.append("</sheets></workbook>").toString());
            put(zip, "xl/_rels/workbook.xml.rels", rels.append("</Relationships>").toString());
            zip.finish();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not build the Excel file", e);
        }
    }

    private List<List<Object>> summary(String title, Comparison c) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of(title));
        rows.add(List.of("Compared on", c.asOf()));
        rows.add(List.of("Base currency", c.baseCurrency()));
        rows.add(List.of("Exchange rates (CNY per unit)", c.valueInCny().toString(), "as of " + c.fxAsOf(), c.fxManual() ? "entered manually" : c.fxSource()));
        rows.add(List.of("Score view", c.scoreBasis() + " / " + c.scorePeriod(), c.includeEquity() ? "including equity" : "excluding equity"));
        rows.add(List.of("Rule versions", String.join(", ", c.ruleCodes())));
        rows.add(List.of("Recommendation", c.recommendation()));
        rows.add(List.of());
        rows.add(List.of("Rank", "Company", "Role", "Region", "Composite (0-100)", "Weight coverage %", "Visa certainty"));
        int rank = 1;
        for (String id : c.ranking()) {
            OfferResult o = c.offers().stream().filter(x -> x.offerId().equals(id)).findFirst().orElseThrow();
            rows.add(List.of(rank++, o.company(), o.title(), o.region() + (o.city() == null ? "" : " / " + o.city()), o.composite(), o.coverage(), o.visaCertainty()));
        }
        rows.add(List.of());
        c.notes().forEach(n -> rows.add(List.of(n)));
        return rows;
    }

    private List<List<Object>> income(Comparison c) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Company", "Currency", "View", "Period", "Gross cash", "Fixed", "Variable", "One-time", "Equity (non-cash)",
                "Employee social / MPF", "Housing fund", "Tax (estimate)", "Take-home (estimate)", "Benefit value", "Living costs",
                "Cost-adjusted take-home", "Fixed share", "Effective hourly", "Commute-adjusted hourly"));
        for (OfferResult o : c.offers()) {
            for (String b : OfferCompareEngine.BASES) {
                for (String p : OfferCompareEngine.PERIODS) {
                    PeriodResult r = o.periods().get(b + "_" + p);
                    boolean hourly = "TARGET".equals(b) && "LONG_TERM".equals(p);
                    rows.add(List.of(o.company(), o.currency(), b, p, val(r.grossCash()), val(r.fixedCash()), val(r.variableCash()), val(r.oneTimeCash()),
                            val(r.equity()), val(r.employeeSocial()), val(r.housingFundEmployee()), val(r.tax()), val(r.netCash()), val(r.benefitValue()),
                            val(r.annualLivingCost()), val(r.costAdjustedNet()), r.fixedShare() == null ? "To confirm" : Math.round(r.fixedShare() * 1000) / 10.0 + "%",
                            hourly ? val(o.hours().effectiveHourly()) : "", hourly ? val(o.hours().commuteAdjustedHourly()) : ""));
                }
            }
        }
        return rows;
    }

    private List<List<Object>> scores(Comparison c) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Company", "Factor", "Score (0-10)", "Weight %", "Contribution", "Kind", "Basis"));
        for (OfferResult o : c.offers()) {
            for (FactorScore s : o.scores()) {
                rows.add(List.of(o.company(), s.factor(), s.score() == null ? "Not scored" : s.score(), s.weight() == null ? "Not weighted" : s.weight(),
                        s.contribution() == null ? "" : s.contribution(), s.kind(), s.basis()));
            }
            rows.add(List.of(o.company(), "COMPOSITE", o.composite() == null ? "Not enough data" : o.composite(), o.coverage(), "", "", ""));
        }
        return rows;
    }

    private List<List<Object>> risks(Comparison c) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Company", "Type", "Level", "Detail"));
        for (OfferResult o : c.offers()) {
            for (Risk r : o.risks()) rows.add(List.of(o.company(), "Risk", r.level(), r.message()));
            for (String m : o.missing()) rows.add(List.of(o.company(), "To confirm", "", m));
            for (String v : o.toVerify()) rows.add(List.of(o.company(), "Rule to verify", "", v));
        }
        return rows;
    }

    private List<List<Object>> steps(Comparison c) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Company", "View", "Step", "Formula", "Value"));
        for (OfferResult o : c.offers()) {
            PeriodResult r = o.periods().get(c.scoreBasis() + "_" + c.scorePeriod());
            for (Step s : r.steps()) rows.add(List.of(o.company(), c.scoreBasis() + " " + c.scorePeriod(), s.label(), s.formula(), val(s.value())));
            for (Step s : o.compositeSteps()) rows.add(List.of(o.company(), "Composite", s.label(), s.formula(), val(s.value())));
        }
        return rows;
    }

    private static Object val(Double v) {
        return v == null ? "To confirm" : Math.round(v * 100) / 100.0;
    }

    private static String sheet(List<List<Object>> rows) {
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        int r = 1;
        for (List<Object> row : rows) {
            x.append("<row r=\"").append(r).append("\">");
            int col = 0;
            for (Object cell : row) {
                String ref = column(col++) + r;
                if (cell instanceof Number n) {
                    x.append("<c r=\"").append(ref).append("\"><v>").append(n).append("</v></c>");
                } else if (cell != null) {
                    x.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(esc(cell.toString())).append("</t></is></c>");
                }
            }
            x.append("</row>");
            r++;
        }
        return x.append("</sheetData></worksheet>").toString();
    }

    static String column(int index) {
        StringBuilder s = new StringBuilder();
        for (int n = index + 1; n > 0; n = (n - 1) / 26) s.insert(0, (char) ('A' + (n - 1) % 26));
        return s.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
