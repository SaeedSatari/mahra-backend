# ADR 0011: Currencies are data
Status: accepted
Listings are priced in IRR or USD. Supported currencies and their decimal places live in the currencies table (IRR 0, USD 2); adding one is an INSERT. Amounts are never converted implicitly. Orders (Phase 4) will carry the currency of the listing they were created from.
