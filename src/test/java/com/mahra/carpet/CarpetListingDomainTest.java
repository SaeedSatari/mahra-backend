package com.mahra.carpet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingDetails;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.carpet.domain.MediaRole;
import com.mahra.carpet.domain.SaleType;
import com.mahra.carpet.domain.Specification;
import com.mahra.carpet.domain.VerifierRole;
import com.mahra.shared.exception.MahraException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CarpetListingDomainTest {
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final UUID ORG = UUID.randomUUID();
    private static final UUID SELLER = UUID.randomUUID();
    private static final UUID VERIFIER = UUID.randomUUID();

    private static Specification spec(BigDecimal width) {
        return new Specification("ISFAHAN", "Isfahan", null, "MEDALLION", null, null, "WOOL", "COTTON", "COTTON",
                "PERSIAN_ASYMMETRIC", 60, null, width, new BigDecimal("300"), null, null, null, true, "MINT",
                null, null, null, null);
    }

    private static ListingDetails details(BigDecimal width, BigDecimal price, String currency) {
        return new ListingDetails("Carpet", "A fine carpet", "NEW_HANDMADE", SaleType.DIRECT, spec(width),
                Set.of("RED"), Set.of(), price, currency);
    }

    private static CarpetListing draft() {
        return CarpetListing.createDraft(ORG, SELLER, details(new BigDecimal("200"), new BigDecimal("1000000"), "IRR"),
                0, NOW);
    }

    private static CarpetListing submitted() {
        CarpetListing l = draft();
        l.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW);
        l.submit(NOW);
        return l;
    }

    @Test
    void everyProvidedAttributeStartsAsSellerDeclared() {
        CarpetListing l = draft();
        assertThat(l.claimStatus(ClaimAttribute.REGION)).isEqualTo(ClaimStatus.SELLER_DECLARED);
        assertThat(l.claimStatus(ClaimAttribute.HANDMADE)).isEqualTo(ClaimStatus.SELLER_DECLARED);
        assertThat(l.claimStatus(ClaimAttribute.PROVENANCE)).isEqualTo(ClaimStatus.UNVERIFIED);
    }

    @Test
    void sellersCanNeverCreateVerifiedClaims() {
        CarpetListing l = submitted();
        assertThatThrownBy(() -> l.verifyClaim(ClaimAttribute.REGION, ClaimStatus.EXPERT_VERIFIED,
                EnumSet.noneOf(VerifierRole.class), SELLER, null, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> l.verifyClaim(ClaimAttribute.REGION, ClaimStatus.DOCUMENT_VERIFIED,
                EnumSet.noneOf(VerifierRole.class), SELLER, null, NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void expertVerificationRequiresTheExpertRole() {
        CarpetListing l = submitted();
        assertThatThrownBy(() -> l.verifyClaim(ClaimAttribute.REGION, ClaimStatus.EXPERT_VERIFIED,
                EnumSet.of(VerifierRole.ADMIN), VERIFIER, null, NOW)).isInstanceOf(MahraException.class);
        l.verifyClaim(ClaimAttribute.REGION, ClaimStatus.EXPERT_VERIFIED, EnumSet.of(VerifierRole.EXPERT), VERIFIER,
                "checked", NOW);
        assertThat(l.claimStatus(ClaimAttribute.REGION)).isEqualTo(ClaimStatus.EXPERT_VERIFIED);
    }

    @Test
    void documentVerificationRequiresAdminAndEvidence() {
        CarpetListing l = draft();
        UUID doc = UUID.randomUUID();
        UUID image = UUID.randomUUID();
        l.attachMedia(image, MediaRole.IMAGE, NOW);
        l.attachMedia(doc, MediaRole.DOCUMENT, NOW);
        l.submit(NOW);
        assertThatThrownBy(() -> l.verifyClaim(ClaimAttribute.DIMENSIONS, ClaimStatus.DOCUMENT_VERIFIED,
                EnumSet.of(VerifierRole.ADMIN), VERIFIER, null, NOW)).isInstanceOf(MahraException.class);

        l.withdraw(NOW);
        l.attachEvidence(ClaimAttribute.DIMENSIONS, doc, NOW);
        l.submit(NOW);
        l.verifyClaim(ClaimAttribute.DIMENSIONS, ClaimStatus.DOCUMENT_VERIFIED, EnumSet.of(VerifierRole.ADMIN),
                VERIFIER, null, NOW);
        assertThat(l.claimStatus(ClaimAttribute.DIMENSIONS)).isEqualTo(ClaimStatus.DOCUMENT_VERIFIED);
    }

    @Test
    void changingAValueResetsOnlyThatClaim() {
        CarpetListing l = submitted();
        l.verifyClaim(ClaimAttribute.DIMENSIONS, ClaimStatus.EXPERT_VERIFIED, EnumSet.of(VerifierRole.EXPERT),
                VERIFIER, null, NOW);
        l.verifyClaim(ClaimAttribute.PILE_MATERIAL, ClaimStatus.EXPERT_VERIFIED, EnumSet.of(VerifierRole.EXPERT),
                VERIFIER, null, NOW);
        l.withdraw(NOW);

        l.updateDetails(details(new BigDecimal("250"), new BigDecimal("1000000"), "IRR"), 0, NOW);
        assertThat(l.claimStatus(ClaimAttribute.DIMENSIONS)).isEqualTo(ClaimStatus.SELLER_DECLARED);
        assertThat(l.claimStatus(ClaimAttribute.PILE_MATERIAL)).isEqualTo(ClaimStatus.EXPERT_VERIFIED);

        // Re-saving identical values (even written differently) keeps the verification.
        l.updateDetails(details(new BigDecimal("250.0"), new BigDecimal("1000000"), "IRR"), 0, NOW);
        assertThat(l.claimStatus(ClaimAttribute.PILE_MATERIAL)).isEqualTo(ClaimStatus.EXPERT_VERIFIED);
    }

    @Test
    void removingAValueRemovesItsClaim() {
        CarpetListing l = draft();
        Specification without = new Specification(null, null, null, "MEDALLION", null, null, "WOOL", "COTTON",
                "COTTON", null, null, null, new BigDecimal("200"), new BigDecimal("300"), null, null, null, true,
                "MINT", null, null, null, null);
        l.updateDetails(new ListingDetails("Carpet", "d", "NEW_HANDMADE", SaleType.DIRECT, without, Set.of(), Set.of(),
                null, null), 0, NOW);
        assertThat(l.claimStatus(ClaimAttribute.REGION)).isEqualTo(ClaimStatus.UNVERIFIED);
        assertThat(l.claimStatus(ClaimAttribute.KNOT_DENSITY)).isEqualTo(ClaimStatus.UNVERIFIED);
    }

    @Test
    void stateMachineAllowsOnlyDefinedTransitions() {
        CarpetListing l = draft();
        assertThatThrownBy(() -> l.approve(NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> l.unpublish(NOW)).isInstanceOf(MahraException.class);
        l.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW);
        l.submit(NOW);
        assertThatThrownBy(() -> l.submit(NOW)).isInstanceOf(MahraException.class);
        l.approve(NOW);
        assertThat(l.status()).isEqualTo(ListingStatus.APPROVED);
        assertThat(l.publishedAt()).isEqualTo(NOW);
        l.archive(NOW);
        assertThatThrownBy(() -> l.submit(NOW)).isInstanceOf(MahraException.class);
        assertThat(ListingStatus.ARCHIVED.allowedNext()).isEmpty();
    }

    @Test
    void submissionNeedsAnImageAndRequiredFields() {
        CarpetListing l = draft();
        assertThatThrownBy(() -> l.submit(NOW)).isInstanceOf(MahraException.class).hasMessageContaining("image");
        CarpetListing minimal = CarpetListing.createDraft(ORG, SELLER, new ListingDetails("T", null, "NEW_HANDMADE", null,
                null, null, null, null, null), 0, NOW);
        minimal.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW);
        assertThatThrownBy(() -> minimal.submit(NOW)).isInstanceOf(MahraException.class)
                .hasMessageContaining("price").hasMessageContaining("description");
    }

    @Test
    void priceRulesDependOnTheCurrency() {
        assertThatThrownBy(() -> CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), new BigDecimal("100.5"), "IRR"), 0, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), new BigDecimal("100.555"), "USD"), 2, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), BigDecimal.ZERO, "USD"), 2, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), new BigDecimal("10"), null), 2, NOW)).isInstanceOf(MahraException.class);
        CarpetListing ok = CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), new BigDecimal("100.50"), "USD"), 2, NOW);
        assertThat(ok.currency()).isEqualTo("USD");
        CarpetListing wholeNumber = CarpetListing.createDraft(ORG, SELLER,
                details(new BigDecimal("200"), new BigDecimal("1.5E+6"), "IRR"), 0, NOW);
        assertThat(wholeNumber.priceAmount()).isEqualByComparingTo("1500000");
    }

    @Test
    void productionPeriodMustBeOrdered() {
        Specification s = new Specification(null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, 1950, 1920, null, null, null, null, null, null, null);
        assertThatThrownBy(() -> CarpetListing.createDraft(ORG, SELLER, new ListingDetails("T", null, "ANTIQUE", null,
                s, null, null, null, null), 0, NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void primaryImageRulesHold() {
        CarpetListing l = draft();
        UUID doc = UUID.randomUUID();
        UUID img1 = UUID.randomUUID();
        UUID img2 = UUID.randomUUID();
        l.attachMedia(doc, MediaRole.DOCUMENT, NOW);
        assertThat(l.primaryImage()).isNull(); // a document is never the primary image
        l.attachMedia(img1, MediaRole.IMAGE, NOW);
        l.attachMedia(img2, MediaRole.DETAIL, NOW);
        assertThat(l.primaryImage().mediaId()).isEqualTo(img1);
        assertThatThrownBy(() -> l.setPrimary(doc, NOW)).isInstanceOf(MahraException.class);
        l.setPrimary(img2, NOW);
        assertThat(l.media().stream().filter(m -> m.isPrimaryImage()).count()).isEqualTo(1);
        l.detachMedia(img2, NOW);
        assertThat(l.primaryImage().mediaId()).isEqualTo(img1);
        assertThatThrownBy(() -> l.reorderMedia(List.of(img1), NOW)).isInstanceOf(MahraException.class);
        l.reorderMedia(List.of(img1, doc), NOW);
        assertThat(l.media().get(0).mediaId()).isEqualTo(img1);
    }

    @Test
    void mediaCanOnlyChangeWhileEditable() {
        CarpetListing l = submitted();
        assertThatThrownBy(() -> l.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> l.updateDetails(details(new BigDecimal("200"), null, null), 0, NOW))
                .isInstanceOf(MahraException.class);
    }

    @Test
    void mediaLimitIsEnforced() {
        CarpetListing l = draft();
        for (int i = 0; i < CarpetListing.MAX_MEDIA; i++) {
            l.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW);
        }
        assertThatThrownBy(() -> l.attachMedia(UUID.randomUUID(), MediaRole.IMAGE, NOW)).isInstanceOf(MahraException.class);
    }
}
