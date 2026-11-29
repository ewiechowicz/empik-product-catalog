package com.empik.pim.domain;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name="categories")
public class Category {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private String name;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="parent_id") private Category parent;
    @OneToMany(mappedBy="parent") private List<Category> children = new ArrayList<>();

    public Long getId(){return id;} public String getName(){return name;} public void setName(String name){this.name=name;}
    public Category getParent(){return parent;} public void setParent(Category parent){this.parent=parent;}
    public List<Category> getChildren(){return children;}
}
