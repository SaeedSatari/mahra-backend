package com.mahra.architecture;

import com.mahra.MahraApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {
    @Test
    void moduleStructureIsValid() {
        ApplicationModules.of(MahraApplication.class).verify();
    }
}
