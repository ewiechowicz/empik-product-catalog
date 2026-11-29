package com.empik.pim.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity @Table(name="dictionary_values")
public class DictionaryValue {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="dictionary_id", nullable=false) private Dictionary dictionary;
    private String value;
    public Long getId(){return id;} public Dictionary getDictionary(){return dictionary;} public void setDictionary(Dictionary dictionary){this.dictionary=dictionary;}
    public String getValue(){return value;} public void setValue(String value){this.value=value;}
}
