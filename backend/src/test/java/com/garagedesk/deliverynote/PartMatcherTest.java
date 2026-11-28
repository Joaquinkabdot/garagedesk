package com.garagedesk.deliverynote;

import static org.assertj.core.api.Assertions.assertThat;

import com.garagedesk.inventory.Part;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartMatcherTest {

    private final PartMatcher matcher = new PartMatcher();

    private final List<Part> catalogue = List.of(
            part("W712/75", "Filtro de aceite Mann W712/75"),
            part("BOSCH-BP1023", "Pastillas de freno delanteras Bosch"),
            part("OIL-5W30-5L", "Aceite Castrol Edge 5W30 C3 5L"),
            part("BAT-E39", "Batería Varta Blue Dynamic E39 70Ah"),
            part("AIR-C2433", "Filtro de aire Mann C 24 033"));

    @Test
    void exactSupplierReferenceWinsWithFullConfidence() {
        PartMatcher.Match match = matcher.match("w 712/75", "anything", catalogue);

        assertThat(match.method()).isEqualTo(MatchMethod.SKU);
        assertThat(match.part().getSku()).isEqualTo("W712/75");
        assertThat(match.confidence()).isEqualByComparingTo("1");
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Pastillas freno del. Bosch              | BOSCH-BP1023",
            "Aceite Castrol Edge 5W-30 C3 5L         | OIL-5W30-5L",
            "Batería Varta Blue Dynamic E39 70Ah     | BAT-E39",
            "BATERIA VARTA E39 70AH BLUE DYNAMIC     | BAT-E39",
            "Filtro aire Mann C24033                 | AIR-C2433"})
    void fuzzyDescriptionMatchesTheRightPart(String description, String expectedSku) {
        PartMatcher.Match match = matcher.match("UNKNOWN-REF", description, catalogue);

        assertThat(match.method()).isEqualTo(MatchMethod.NAME);
        assertThat(match.part().getSku()).isEqualTo(expectedSku);
        assertThat(match.confidence()).isBetween(new BigDecimal("0.6"), new BigDecimal("0.95"));
    }

    @Test
    void unrelatedItemsStayUnmatched() {
        PartMatcher.Match match = matcher.match("LDR-2045", "Escobilla limpiaparabrisas 600mm", catalogue);

        assertThat(match.method()).isEqualTo(MatchMethod.NONE);
        assertThat(match.part()).isNull();
    }

    @Test
    void sharingOneGenericWordIsNotEnough() {
        // "filtro" + "mann" alone must not turn an oil filter into an air filter.
        PartMatcher.Match match = matcher.match(null, "Filtro combustible Mann WK 820", catalogue);

        assertThat(match.method()).isEqualTo(MatchMethod.NONE);
    }

    @Test
    void tokensFoldAccentsCaseAndJoinedReferences() {
        assertThat(PartMatcher.tokens("Batería 5W-30, C/ 24.033 de la casa"))
                .containsExactly("bateria", "5w30", "c", "24033", "casa");
    }

    private static Part part(String sku, String name) {
        return new Part(sku, name, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO);
    }
}
