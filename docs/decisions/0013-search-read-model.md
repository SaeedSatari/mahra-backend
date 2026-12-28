# ADR 0013: Search as a synchronously maintained read model
Status: accepted
Search queries a denormalized table (listing_search plus color and claim child tables) using PostgreSQL full-text search (simple dictionary) over Persian-normalized text, and trigram similarity per word for typos.
The read model is updated by synchronous in-process event listeners (ListingPublished/Updated/Unpublished, AvailabilityChanged, SellerVerificationChanged) inside the publisher's transaction: the index cannot disagree with committed data. It can be rebuilt with POST /api/v1/admin/marketplace/reindex.
Persian normalization: Arabic/Persian letter variants unified, diacritics, tatweel and ZWNJ removed, all digit systems converted to ASCII.
The SearchRepository interface hides PostgreSQL so OpenSearch could replace it. Trade-off: indexing cost is added to the request that changes a listing; acceptable at this scale, to be revisited (outbox + async indexer) if write latency matters.
