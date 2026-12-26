package com.mahra.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.identity.domain.ContactNormalizer;
import com.mahra.identity.domain.PasswordPolicy;
import com.mahra.shared.exception.MahraException;
import org.junit.jupiter.api.Test;

class ContactNormalizerTest {

    @Test
    void emailsAreLowercasedAndTrimmed() {
        assertThat(ContactNormalizer.email("  Saeed@Example.COM ")).isEqualTo("saeed@example.com");
    }

    @Test
    void invalidEmailsAreRejected() {
        assertThatThrownBy(() -> ContactNormalizer.email("not-an-email")).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> ContactNormalizer.email(" ")).isInstanceOf(MahraException.class);
    }

    @Test
    void iranianMobileNumbersBecomeE164() {
        assertThat(ContactNormalizer.phone("09121234567")).isEqualTo("+989121234567");
        assertThat(ContactNormalizer.phone("0912-123-4567")).isEqualTo("+989121234567");
        assertThat(ContactNormalizer.phone("00989121234567")).isEqualTo("+989121234567");
        assertThat(ContactNormalizer.phone("+98 912 123 4567")).isEqualTo("+989121234567");
    }

    @Test
    void persianAndArabicDigitsAreAccepted() {
        assertThat(ContactNormalizer.phone("۰۹۱۲۱۲۳۴۵۶۷")).isEqualTo("+989121234567");
        assertThat(ContactNormalizer.phone("٠٩١٢١٢٣٤٥٦٧")).isEqualTo("+989121234567");
    }

    @Test
    void otherCountriesAreSupportedInE164() {
        assertThat(ContactNormalizer.phone("+49 151 2345 6789")).isEqualTo("+4915123456789");
    }

    @Test
    void invalidNumbersAreRejected() {
        assertThatThrownBy(() -> ContactNormalizer.phone("12345")).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> ContactNormalizer.phone("+982112345678")).isInstanceOf(MahraException.class); // landline
        assertThatThrownBy(() -> ContactNormalizer.phone("abc")).isInstanceOf(MahraException.class);
    }

    @Test
    void passwordPolicyEnforcesLengthAndComposition() {
        PasswordPolicy.validate("Correct-horse-9");
        assertThatThrownBy(() -> PasswordPolicy.validate("short1")).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("onlyletterspassword")).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("1234567890123")).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("a@b.com12345", "A@B.COM12345"))
                .isInstanceOf(MahraException.class);
    }
}
