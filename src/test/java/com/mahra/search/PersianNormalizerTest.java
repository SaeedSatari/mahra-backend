package com.mahra.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.search.domain.PersianNormalizer;
import org.junit.jupiter.api.Test;

class PersianNormalizerTest {

    @Test
    void arabicLookAlikeLettersAreUnified() {
        assertThat(PersianNormalizer.normalize("\u0642\u0627\u0644\u064A \u0643\u0627\u0634\u0627\u0646"))
                .isEqualTo(PersianNormalizer.normalize("\u0642\u0627\u0644\u06CC \u06A9\u0627\u0634\u0627\u0646"));
    }

    @Test
    void zeroWidthNonJoinerAndTatweelDoNotMatter() {
        String withZwnj = "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645";
        String without = "\u0645\u06CC\u062E\u0648\u0627\u0647\u0645";
        assertThat(PersianNormalizer.normalize(withZwnj)).isEqualTo(PersianNormalizer.normalize(without));
        assertThat(PersianNormalizer.normalize("\u0627\u0640\u0635\u0640\u0641")).isEqualTo("\u0627\u0635\u0641");
    }

    @Test
    void alefVariantsAndDiacriticsAreFolded() {
        assertThat(PersianNormalizer.normalize("\u0622\u0628")).isEqualTo(PersianNormalizer.normalize("\u0627\u0628"));
        assertThat(PersianNormalizer.normalize("\u0645\u064E\u0634\u0647\u062F")).isEqualTo(
                PersianNormalizer.normalize("\u0645\u0634\u0647\u062F"));
    }

    @Test
    void allDigitSystemsBecomeAscii() {
        assertThat(PersianNormalizer.normalize("\u06F1\u06F2\u06F3")).isEqualTo("123");   // Persian digits
        assertThat(PersianNormalizer.normalize("\u0661\u0662\u0663")).isEqualTo("123");   // Arabic-Indic digits
        assertThat(PersianNormalizer.normalize("size 200x300")).isEqualTo("size 200x300");
    }

    @Test
    void latinTextIsLowerCasedAndPunctuationBecomesSpaces() {
        assertThat(PersianNormalizer.normalize("  Isfahan, MEDALLION - carpet!  ")).isEqualTo("isfahan medallion carpet");
        assertThat(PersianNormalizer.normalize(null)).isEmpty();
        assertThat(PersianNormalizer.normalize("   ")).isEmpty();
    }

    @Test
    void tokensContainOnlyLettersAndDigits() {
        assertThat(PersianNormalizer.tokens("a:* & b'c; d")).containsExactly("a", "b", "c", "d");
        assertThat(PersianNormalizer.tokens("")).isEmpty();
    }
}
