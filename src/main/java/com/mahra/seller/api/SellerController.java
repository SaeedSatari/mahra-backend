package com.mahra.seller.api;

import com.mahra.seller.application.SellerCommands.RegisterSeller;
import com.mahra.seller.application.SellerCommands.StoreDetails;
import com.mahra.seller.application.SellerCommands.UpdateProfile;
import com.mahra.seller.application.SellerService;
import com.mahra.seller.application.SellerViews.OrganizationView;
import com.mahra.seller.application.SellerViews.StaffView;
import com.mahra.seller.domain.SellerType;
import com.mahra.seller.domain.StaffRole;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller-organizations")
@Tag(name = "Sellers")
class SellerController {
    private final SellerService sellers;

    SellerController(SellerService sellers) {
        this.sellers = sellers;
    }

    record StoreRequest(@NotBlank @Size(max = 120) String name, @Size(max = 4000) String description,
                        @Size(max = 250) String addressLine, @Size(max = 100) String city,
                        @Size(max = 100) String province,
                        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be an ISO 3166-1 alpha-2 code") String country,
                        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
                        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {
        StoreDetails toDetails() {
            return new StoreDetails(name, description, addressLine, city, province, country, latitude, longitude);
        }
    }

    record RegisterRequest(@NotNull SellerType type, @NotBlank @Size(max = 200) String legalName,
                           @NotBlank @Size(max = 120) String displayName,
                           @Email @Size(max = 254) String contactEmail, @Size(max = 32) String contactPhone,
                           @NotBlank @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,38}[a-z0-9]$",
                                   message = "3-40 characters: lowercase letters, digits and hyphens") String slug,
                           @NotNull @Valid StoreRequest store) {}

    record ProfileRequest(@NotBlank @Size(max = 200) String legalName, @NotBlank @Size(max = 120) String displayName,
                          @Email @Size(max = 254) String contactEmail, @Size(max = 32) String contactPhone) {}

    record AddStaffRequest(@NotBlank @Email @Size(max = 254) String email, @NotNull StaffRole role) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrganizationView register(@Valid @RequestBody RegisterRequest r) {
        return sellers.register(CurrentUser.id(), new RegisterSeller(r.type(), r.legalName(), r.displayName(),
                r.contactEmail(), r.contactPhone(), r.slug(), r.store().toDetails()));
    }

    @GetMapping("/mine")
    List<OrganizationView> mine() {
        return sellers.mine(CurrentUser.id());
    }

    @GetMapping("/{orgId}")
    OrganizationView get(@PathVariable UUID orgId) {
        return sellers.get(orgId, CurrentUser.id());
    }

    @PatchMapping("/{orgId}")
    OrganizationView updateProfile(@PathVariable UUID orgId, @Valid @RequestBody ProfileRequest r) {
        return sellers.updateProfile(orgId, CurrentUser.id(),
                new UpdateProfile(r.legalName(), r.displayName(), r.contactEmail(), r.contactPhone()));
    }

    @PutMapping("/{orgId}/store")
    OrganizationView updateStore(@PathVariable UUID orgId, @Valid @RequestBody StoreRequest r) {
        return sellers.updateStore(orgId, CurrentUser.id(), r.toDetails());
    }

    @GetMapping("/{orgId}/staff")
    List<StaffView> staff(@PathVariable UUID orgId) {
        return sellers.listStaff(orgId, CurrentUser.id());
    }

    @PostMapping("/{orgId}/staff")
    @ResponseStatus(HttpStatus.CREATED)
    StaffView addStaff(@PathVariable UUID orgId, @Valid @RequestBody AddStaffRequest r) {
        return sellers.addStaff(orgId, CurrentUser.id(), r.email(), r.role());
    }

    @DeleteMapping("/{orgId}/staff/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeStaff(@PathVariable UUID orgId, @PathVariable UUID userId) {
        sellers.removeStaff(orgId, CurrentUser.id(), userId);
    }
}
