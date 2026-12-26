package com.mahra.seller.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stores")
public class Store {
    @Id
    private UUID id;
    private UUID organizationId;
    private String slug;
    private String name;
    private String description;
    private String addressLine;
    private String city;
    private String province;
    private String country;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected Store() {}

    public static Store create(UUID organizationId, String slug, String name, String description, String addressLine,
                               String city, String province, String country, BigDecimal latitude,
                               BigDecimal longitude, Instant now) {
        Store s = new Store();
        s.id = UUID.randomUUID();
        s.organizationId = organizationId;
        s.slug = slug;
        s.createdAt = now;
        s.apply(name, description, addressLine, city, province, country, latitude, longitude, now);
        return s;
    }

    /** The slug is part of public URLs and is deliberately immutable. */
    public void apply(String name, String description, String addressLine, String city, String province,
                      String country, BigDecimal latitude, BigDecimal longitude, Instant now) {
        this.name = name;
        this.description = description;
        this.addressLine = addressLine;
        this.city = city;
        this.province = province;
        this.country = country;
        this.latitude = latitude;
        this.longitude = longitude;
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public UUID organizationId() { return organizationId; }
    public String slug() { return slug; }
    public String name() { return name; }
    public String description() { return description; }
    public String addressLine() { return addressLine; }
    public String city() { return city; }
    public String province() { return province; }
    public String country() { return country; }
    public BigDecimal latitude() { return latitude; }
    public BigDecimal longitude() { return longitude; }
}
