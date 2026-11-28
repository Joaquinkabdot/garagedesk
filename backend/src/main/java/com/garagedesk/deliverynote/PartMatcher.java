package com.garagedesk.deliverynote;

import com.garagedesk.inventory.Part;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Links a delivery-note line to a catalogue part. An exact supplier reference wins; otherwise the
 * descriptions are compared token by token, tolerating accents, punctuation and the abbreviations
 * distributors print ("del." for "delanteras"). Name matches never reach full confidence, so the
 * reviewer always sees them flagged.
 */
@Component
public class PartMatcher {

    static final double NAME_THRESHOLD = 0.6;
    private static final double MAX_NAME_CONFIDENCE = 0.95;
    private static final int MIN_PREFIX = 3;
    private static final Set<String> STOPWORDS = Set.of("de", "la", "el", "los", "las", "para", "con", "y", "en", "a");

    public Match match(String supplierSku, String description, Collection<Part> catalogue) {
        if (supplierSku != null && !supplierSku.isBlank()) {
            String sku = Part.normalizeSku(supplierSku);
            for (Part part : catalogue) {
                if (part.getSkuKey().equals(sku)) {
                    return new Match(part, MatchMethod.SKU, BigDecimal.ONE.setScale(3));
                }
            }
        }
        List<String> lineTokens = tokens(description);
        Part best = null;
        double bestScore = 0;
        for (Part part : catalogue) {
            double score = similarity(lineTokens, tokens(part.getName()));
            if (score > bestScore) {
                best = part;
                bestScore = score;
            }
        }
        if (best == null || bestScore < NAME_THRESHOLD) {
            return Match.none();
        }
        double confidence = Math.min(bestScore, MAX_NAME_CONFIDENCE);
        return new Match(best, MatchMethod.NAME, BigDecimal.valueOf(confidence).setScale(3, RoundingMode.HALF_UP));
    }

    /** Dice coefficient over tokens, where a token also matches a longer token it is a prefix of. */
    static double similarity(List<String> a, List<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        boolean[] used = new boolean[b.size()];
        int matches = 0;
        for (String ta : a) {
            for (int i = 0; i < b.size(); i++) {
                if (!used[i] && tokensMatch(ta, b.get(i))) {
                    used[i] = true;
                    matches++;
                    break;
                }
            }
        }
        return 2.0 * matches / (a.size() + b.size());
    }

    private static boolean tokensMatch(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        String shorter = a.length() <= b.length() ? a : b;
        String longer = shorter == a ? b : a;
        return shorter.length() >= MIN_PREFIX && longer.startsWith(shorter) && !Character.isDigit(shorter.charAt(0));
    }

    static List<String> tokens(String text) {
        if (text == null) {
            return List.of();
        }
        String folded = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("(?<=[a-z0-9])[-/.](?=[a-z0-9])", "")
                .replaceAll("[^a-z0-9]+", " ")
                .strip();
        if (folded.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(folded.split(" "))
                .filter(t -> !STOPWORDS.contains(t))
                .collect(Collectors.toList());
    }

    public record Match(Part part, MatchMethod method, BigDecimal confidence) {

        static Match none() {
            return new Match(null, MatchMethod.NONE, BigDecimal.ZERO.setScale(3));
        }
    }
}
