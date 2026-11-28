package com.garagedesk.deliverynote.extraction;

import com.garagedesk.common.Money;
import com.garagedesk.common.UnprocessableException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic parser for text delivery notes in the column layout Spanish parts distributors
 * print (and that OCR tools reproduce): {@code REF  DESCRIPTION  QTY  PRICE  [AMOUNT]}, plus a
 * semicolon-separated export format. It is the "simulated AI" used when no API key is configured,
 * so the whole flow - draft, catalogue matching, review, stock intake - works offline and in CI.
 */
public class RuleBasedDeliveryNoteExtractor implements DeliveryNoteExtractor {

    private static final String NUMBER = "\\d{1,3}(?:\\.\\d{3})*(?:,\\d{1,4})?|\\d+(?:[.,]\\d{1,4})?";

    /** Columns separated by two or more spaces or tabs, the way fixed-width documents survive OCR. */
    private static final Pattern COLUMN_LINE = Pattern.compile(
            "^(?<sku>[A-Za-z0-9][A-Za-z0-9./\\-]{2,})(?:\\s{2,}|\\t+)(?<desc>.+?)(?:\\s{2,}|\\t+)"
                    + "(?<qty>" + NUMBER + ")\\s+(?<price>" + NUMBER + ")\\s*€?"
                    + "(?:\\s+(?<amount>" + NUMBER + ")\\s*€?)?\\s*$");

    private static final Pattern CSV_LINE = Pattern.compile(
            "^(?<sku>[^;]*);(?<desc>[^;]+);(?<qty>" + NUMBER + ");(?<price>" + NUMBER + ")(?:;(?<amount>" + NUMBER + "))?;?\\s*$");

    private static final Pattern TAX_ID = Pattern.compile("\\b(?:C\\.?I\\.?F|N\\.?I\\.?F)\\.?\\s*:?\\s*([A-Z]-?\\d{7}[A-Z0-9])\\b",
            Pattern.CASE_INSENSITIVE);
    /** "Nº Albarán: AL-2026-00871", "Albarán nº 4471"... The value must contain at least one digit. */
    private static final Pattern NOTE_NUMBER = Pattern.compile(
            "(?:N[ºo°.]*\\s*(?:de\\s+)?albar[aá]n|albar[aá]n\\s*(?:n[ºo°.]*|num(?:ero)?\\.?)?)\\s*[:#]?\\s*"
                    + "((?=[A-Z0-9/\\-]*\\d)[A-Z0-9][A-Z0-9/\\-]{2,})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DATE = Pattern.compile("\\bfecha\\s*:?\\s*(\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BASE_TOTAL = Pattern.compile("base\\s+imponible\\s*:?\\s*(" + NUMBER + ")",
            Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter[] DATE_FORMATS = {
            DateTimeFormatter.ofPattern("d/M/uuuu"), DateTimeFormatter.ofPattern("d-M-uuuu"),
            DateTimeFormatter.ofPattern("d.M.uuuu"), DateTimeFormatter.ofPattern("d/M/uu")};
    private static final BigDecimal TOLERANCE = new BigDecimal("0.02");

    @Override
    public String name() {
        return "rule-based";
    }

    @Override
    public boolean supports(DeliveryNoteSource source) {
        return source.isText();
    }

    @Override
    public ExtractedDeliveryNote extract(DeliveryNoteSource source) {
        if (!supports(source)) {
            throw new UnprocessableException("The offline parser only reads text delivery notes. "
                    + "Configure ANTHROPIC_API_KEY to extract data from photos and PDFs.");
        }
        String text = source.text().replace("\r", "");
        List<String> warnings = new ArrayList<>();
        List<ExtractedDeliveryNote.Line> lines = new ArrayList<>();

        for (String rawLine : text.split("\n")) {
            String line = rawLine.strip();
            parseLine(line).ifPresent(parsed -> {
                lines.add(parsed.line());
                parsed.amount().ifPresent(amount -> {
                    BigDecimal expected = Money.times(parsed.line().unitPrice(), parsed.line().quantity());
                    if (expected.subtract(amount).abs().compareTo(TOLERANCE) > 0) {
                        warnings.add("Line '" + parsed.line().description() + "': " + parsed.line().quantity()
                                + " x " + parsed.line().unitPrice() + " = " + expected
                                + " but the document says " + amount);
                    }
                });
            });
        }
        if (lines.isEmpty()) {
            throw new UnprocessableException("No item lines were recognised in the delivery note");
        }

        String supplier = firstNonBlankLine(text);
        String taxId = find(TAX_ID, text).map(s -> s.replace("-", "").toUpperCase()).orElse(null);
        String number = find(NOTE_NUMBER, text).orElse(null);
        LocalDate date = find(DATE, text).flatMap(SpanishDates::parse).orElse(null);
        if (taxId == null) {
            warnings.add("Supplier tax id (CIF) not found");
        }
        if (number == null) {
            warnings.add("Delivery note number not found");
        }
        if (date == null) {
            warnings.add("Delivery note date not found");
        }
        find(BASE_TOTAL, text).map(SpanishNumbers::parse).ifPresent(base -> {
            BigDecimal sum = lines.stream().map(l -> Money.times(l.unitPrice(), l.quantity()))
                    .reduce(Money.ZERO, BigDecimal::add);
            if (sum.subtract(base).abs().compareTo(TOLERANCE) > 0) {
                warnings.add("Lines add up to " + sum + " but the taxable base on the document is " + Money.of(base)
                        + " - some lines may be missing");
            }
        });
        return new ExtractedDeliveryNote(supplier, taxId, number, date, lines, warnings);
    }

    private static Optional<ParsedLine> parseLine(String line) {
        for (Pattern pattern : new Pattern[] {COLUMN_LINE, CSV_LINE}) {
            Matcher m = pattern.matcher(line);
            if (m.matches()) {
                try {
                    String sku = m.group("sku").strip();
                    var parsed = new ExtractedDeliveryNote.Line(sku.isEmpty() ? null : sku, m.group("desc").strip(),
                            SpanishNumbers.parse(m.group("qty")), Money.of(SpanishNumbers.parse(m.group("price"))));
                    if (parsed.quantity().signum() <= 0) {
                        return Optional.empty();
                    }
                    Optional<BigDecimal> amount = Optional.ofNullable(m.group("amount")).map(SpanishNumbers::parse);
                    return Optional.of(new ParsedLine(parsed, amount));
                } catch (NumberFormatException e) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<String> find(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    private static String firstNonBlankLine(String text) {
        return text.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst().orElse(null);
    }

    private record ParsedLine(ExtractedDeliveryNote.Line line, Optional<BigDecimal> amount) {
    }

    static final class SpanishDates {

        private SpanishDates() {
        }

        static Optional<LocalDate> parse(String raw) {
            for (DateTimeFormatter f : DATE_FORMATS) {
                try {
                    return Optional.of(LocalDate.parse(raw, f));
                } catch (DateTimeParseException ignored) {
                    // try the next format
                }
            }
            return Optional.empty();
        }
    }
}
