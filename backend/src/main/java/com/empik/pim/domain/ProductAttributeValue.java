package com.empik.pim.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity @Table(name="product_attribute_values")
public class ProductAttributeValue {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="product_id", nullable=false) private Product product;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="attribute_id", nullable=false) private AttributeDefinition attribute;
    @Column(name="text_value") private String textValue;
    @Column(name="number_value") private BigDecimal numberValue;
    @Column(name="boolean_value") private Boolean booleanValue;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="dictionary_value_id") private DictionaryValue dictionaryValue;

    public Product getProduct(){return product;} public void setProduct(Product product){this.product=product;}
    public AttributeDefinition getAttribute(){return attribute;} public void setAttribute(AttributeDefinition attribute){this.attribute=attribute;}
    public String getTextValue(){return textValue;} public void setTextValue(String textValue){this.textValue=textValue;}
    public BigDecimal getNumberValue(){return numberValue;} public void setNumberValue(BigDecimal numberValue){this.numberValue=numberValue;}
    public Boolean getBooleanValue(){return booleanValue;} public void setBooleanValue(Boolean booleanValue){this.booleanValue=booleanValue;}
    public DictionaryValue getDictionaryValue(){return dictionaryValue;} public void setDictionaryValue(DictionaryValue dictionaryValue){this.dictionaryValue=dictionaryValue;}
}
