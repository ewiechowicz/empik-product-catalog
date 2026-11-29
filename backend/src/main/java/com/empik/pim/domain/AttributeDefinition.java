package com.empik.pim.domain;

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
import jakarta.persistence.Table;

@Entity @Table(name="attribute_definitions")
public class AttributeDefinition {
    public enum Type {TEXT, NUMBER, BOOLEAN, DICTIONARY}
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private String code;
    private String name;
    @Enumerated(EnumType.STRING) @Column(name="attribute_type") private Type type;
    @Column(name="required_flag") private boolean required;
    @Column(name="multi_valued") private boolean multiValued;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="dictionary_id") private Dictionary dictionary;
    public Long getId(){return id;} public String getCode(){return code;} public String getName(){return name;}
    public Type getType(){return type;} public boolean isRequired(){return required;} public boolean isMultiValued(){return multiValued;}
    public Dictionary getDictionary(){return dictionary;} public void setDictionary(Dictionary dictionary){this.dictionary=dictionary;}
}
