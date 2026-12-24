package com.paylink.integration;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Reads the CSV format shared by the billers: reference,biller_reference,amount */
public final class SettlementCsv {

    private static final String HEADER = "reference,biller_reference,amount";

    private SettlementCsv() {
    }

    public static List<SettlementLine> parse(String content) {
        List<String> rows = content.lines().map(String::trim).filter(row -> !row.isEmpty()).toList();
        if (rows.isEmpty() || !rows.get(0).equalsIgnoreCase(HEADER)) {
            throw new IllegalArgumentException("The first line must be: " + HEADER);
        }

        List<SettlementLine> lines = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            String[] cells = rows.get(i).split(",", -1);
            if (cells.length != 3 || cells[0].isBlank() || cells[0].trim().length() > 100) {
                throw new IllegalArgumentException("Row " + (i + 1) + " does not have a valid reference and 3 columns");
            }
            try {
                lines.add(new SettlementLine(cells[0].trim(), cells[1].trim(), new BigDecimal(cells[2].trim())));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Row " + (i + 1) + " has an invalid amount", ex);
            }
        }
        return lines;
    }
}
