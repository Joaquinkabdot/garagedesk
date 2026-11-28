package com.garagedesk.deliverynote.extraction;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.Base64PdfSource;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.DocumentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.TextBlockParam;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.garagedesk.common.ExternalServiceException;
import com.garagedesk.common.Money;
import com.garagedesk.common.UnprocessableException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads delivery notes with Claude using structured outputs: the response is constrained to the
 * JSON schema derived from {@link ClaudeDeliveryNote}, so there is no free-text parsing. Photos and
 * PDFs are sent as image/document blocks; text is sent as-is.
 */
public class ClaudeDeliveryNoteExtractor implements DeliveryNoteExtractor {

    private static final Logger log = LoggerFactory.getLogger(ClaudeDeliveryNoteExtractor.class);

    static final String SYSTEM_PROMPT = """
            You read supplier delivery notes (albaranes) received by a Spanish car repair workshop and
            transcribe them into structured data for stock intake. A person reviews your output before
            anything is booked, so transcribe faithfully: never guess a value that is not printed.

            - One entry in "lines" per item line on the note. Skip headers, subtotals, taxes, transport
              and deposit lines.
            - quantity and unitPrice are numbers; the note uses Spanish formatting ("1.234,50" means
              1234.50). unitPrice is the price per unit before VAT.
            - supplierSku is the supplier's reference/código for the item, or an empty string if absent.
            - supplierTaxId is the supplier's CIF/NIF without spaces or dashes, or an empty string.
            - noteDate is ISO-8601 (yyyy-MM-dd), or an empty string if not printed.
            - Put anything you could not read with confidence (blurred digits, cut-off lines, totals
              that do not add up) in "warnings", one short sentence each, in English.
            """;

    private final AnthropicClient client;
    private final String model;

    public ClaudeDeliveryNoteExtractor(AnthropicClient client, String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public String name() {
        return "claude:" + model;
    }

    @Override
    public boolean supports(DeliveryNoteSource source) {
        return source.isText() || source.isImage() || source.isPdf();
    }

    @Override
    public ExtractedDeliveryNote extract(DeliveryNoteSource source) {
        if (!supports(source)) {
            throw new UnprocessableException("Unsupported file type: " + source.contentType());
        }
        StructuredMessageCreateParams<ClaudeDeliveryNote> params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(SYSTEM_PROMPT)
                .outputConfig(ClaudeDeliveryNote.class)
                .addUserMessageOfContentBlockParams(content(source))
                .build();
        StructuredMessage<ClaudeDeliveryNote> response;
        try {
            response = client.messages().create(params);
        } catch (AnthropicException e) {
            log.warn("Claude extraction failed: {}", e.getMessage());
            throw new ExternalServiceException("The AI provider could not process the delivery note", e);
        }
        StopReason stop = response.stopReason().orElse(null);
        if (StopReason.REFUSAL.equals(stop)) {
            throw new UnprocessableException("The AI provider declined to process this document");
        }
        if (StopReason.MAX_TOKENS.equals(stop)) {
            throw new UnprocessableException("The delivery note is too long to extract in one request");
        }
        ClaudeDeliveryNote note = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .findFirst()
                .orElseThrow(() -> new UnprocessableException("The AI provider returned no structured data"));
        return toDomain(note);
    }

    private static List<ContentBlockParam> content(DeliveryNoteSource source) {
        List<ContentBlockParam> blocks = new ArrayList<>();
        String instruction = "Extract the delivery note.";
        if (source.isImage()) {
            blocks.add(ContentBlockParam.ofImage(ImageBlockParam.builder()
                    .source(Base64ImageSource.builder()
                            .mediaType(Base64ImageSource.MediaType.of(source.contentType()))
                            .data(Base64.getEncoder().encodeToString(source.content()))
                            .build())
                    .build()));
        } else if (source.isPdf()) {
            blocks.add(ContentBlockParam.ofDocument(DocumentBlockParam.builder()
                    .source(Base64PdfSource.builder()
                            .data(Base64.getEncoder().encodeToString(source.content()))
                            .build())
                    .build()));
        } else {
            instruction = "Extract the delivery note below.\n\n<delivery_note>\n" + source.text()
                    + "\n</delivery_note>";
        }
        blocks.add(ContentBlockParam.ofText(TextBlockParam.builder().text(instruction).build()));
        return blocks;
    }

    static ExtractedDeliveryNote toDomain(ClaudeDeliveryNote note) {
        List<String> warnings = new ArrayList<>(note.warnings() == null ? List.of() : note.warnings());
        List<ExtractedDeliveryNote.Line> lines = new ArrayList<>();
        for (ClaudeDeliveryNote.Item item : note.lines() == null ? List.<ClaudeDeliveryNote.Item>of() : note.lines()) {
            if (item.quantity() == null || item.unitPrice() == null || item.quantity().signum() <= 0
                    || item.unitPrice().signum() < 0 || blank(item.description())) {
                warnings.add("Skipped an unreadable line: " + item);
                continue;
            }
            lines.add(new ExtractedDeliveryNote.Line(emptyToNull(item.supplierSku()), item.description().strip(),
                    item.quantity(), Money.of(item.unitPrice())));
        }
        if (lines.isEmpty()) {
            throw new UnprocessableException("No item lines were recognised in the delivery note");
        }
        LocalDate date = parseDate(note.noteDate()).orElse(null);
        return new ExtractedDeliveryNote(emptyToNull(note.supplierName()),
                Optional.ofNullable(emptyToNull(note.supplierTaxId())).map(s -> s.replaceAll("[\\s-]", "").toUpperCase())
                        .orElse(null),
                emptyToNull(note.noteNumber()), date, lines, warnings);
    }

    private static Optional<LocalDate> parseDate(String raw) {
        if (blank(raw)) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(raw.strip()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String emptyToNull(String s) {
        return blank(s) ? null : s.strip();
    }

    /** Schema sent to Claude as the structured output format. */
    record ClaudeDeliveryNote(
            @JsonPropertyDescription("Supplier company name as printed") String supplierName,
            @JsonPropertyDescription("Supplier CIF/NIF, or empty string") String supplierTaxId,
            @JsonPropertyDescription("Delivery note number, or empty string") String noteNumber,
            @JsonPropertyDescription("Delivery note date as yyyy-MM-dd, or empty string") String noteDate,
            List<Item> lines,
            @JsonPropertyDescription("Anything uncertain, one short sentence each") List<String> warnings) {

        record Item(
                @JsonPropertyDescription("Supplier reference, or empty string") String supplierSku,
                String description,
                BigDecimal quantity,
                @JsonPropertyDescription("Price per unit before VAT") BigDecimal unitPrice) {
        }
    }
}
