package com.mahra.carpet.api;

import com.mahra.carpet.application.ReferenceDataService;
import com.mahra.carpet.domain.RefValue;
import com.mahra.carpet.domain.ReferenceCategory;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reference")
@Tag(name = "Reference data")
class ReferenceDataController {
    private final ReferenceDataService reference;

    ReferenceDataController(ReferenceDataService reference) {
        this.reference = reference;
    }

    @GetMapping("/{category}")
    @Operation(summary = "Controlled vocabularies with Persian and English names",
            description = "Categories: regions, designs, materials, colors, carpet-types, conditions, knot-types")
    List<RefValue> list(@PathVariable String category) {
        ReferenceCategory c = ReferenceCategory.fromSlug(category).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Unknown reference category."));
        return reference.list(c);
    }
}
