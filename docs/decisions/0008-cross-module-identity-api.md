# ADR 0008: Identity exposes a narrow public API
Status: accepted
Other modules use only types in the identity base package (Role, UserSummary, UserDirectory). Everything in identity.* subpackages is internal and enforced by Spring Modulith.
Seller grants SELLER / SELLER_STAFF through UserDirectory; admins cannot grant those two roles manually.
