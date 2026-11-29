package com.empik.pim.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity @Table(name="products")
public class Product {
    public enum Status {DRAFT, ACTIVE}
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(unique=true, nullable=false) private String ean;
    private String name;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="category_id", nullable=false) private Category category;
    @Enumerated(EnumType.STRING) private Status status;
    @Version private long version;
    @Column(name="created_at", insertable=false, updatable=false) private Instant createdAt;
    @Column(name="updated_at", insertable=false) private Instant updatedAt;
    @OneToMany(mappedBy="product", cascade=CascadeType.ALL, orphanRemoval=true) private List<ProductAttributeValue> attributeValues=new ArrayList<>();

    public Long getId(){return id;} public String getEan(){return ean;} public void setEan(String ean){this.ean=ean;}
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public Category getCategory(){return category;} public void setCategory(Category category){this.category=category;}
    public Status getStatus(){return status;} public void setStatus(Status status){this.status=status;}
    public long getVersion(){return version;} public Instant getUpdatedAt(){return updatedAt;}
    public void markUpdated() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        updatedAt = updatedAt == null || now.isAfter(updatedAt) ? now : updatedAt.plus(1, ChronoUnit.MICROS);
    }
    public List<ProductAttributeValue> getAttributeValues(){return attributeValues;}
}
