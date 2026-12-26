/**
 * Shared kernel: cross-cutting technical building blocks only (errors, security wiring,
 * observability, storage and cache configuration). No business logic belongs here.
 * Declared OPEN so every business module may depend on it.
 */
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package com.mahra.shared;
