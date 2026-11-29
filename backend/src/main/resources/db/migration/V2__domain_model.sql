CREATE TABLE dictionaries (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(255) NOT NULL,
    CONSTRAINT uq_dictionaries_code UNIQUE (code)
);

CREATE TABLE dictionary_values (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    dictionary_id BIGINT NOT NULL,
    value VARCHAR(255) NOT NULL,
    CONSTRAINT fk_dictionary_values_dictionary FOREIGN KEY (dictionary_id) REFERENCES dictionaries(id),
    CONSTRAINT uq_dictionary_values_dictionary_value UNIQUE (dictionary_id, value),
    INDEX idx_dictionary_values_lookup (dictionary_id, value)
);

CREATE TABLE categories (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    parent_id BIGINT NULL,
    name VARCHAR(255) NOT NULL,
    CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories(id),
    INDEX idx_categories_parent (parent_id)
);

CREATE TABLE attribute_definitions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(255) NOT NULL,
    attribute_type VARCHAR(20) NOT NULL,
    required_flag BOOLEAN NOT NULL DEFAULT FALSE,
    multi_valued BOOLEAN NOT NULL DEFAULT FALSE,
    dictionary_id BIGINT NULL,
    CONSTRAINT uq_attribute_definitions_code UNIQUE (code),
    CONSTRAINT ck_attribute_type CHECK (attribute_type IN ('TEXT','NUMBER','BOOLEAN','DICTIONARY')),
    CONSTRAINT ck_dictionary_type CHECK ((attribute_type = 'DICTIONARY' AND dictionary_id IS NOT NULL) OR (attribute_type <> 'DICTIONARY' AND dictionary_id IS NULL)),
    CONSTRAINT fk_attribute_dictionary FOREIGN KEY (dictionary_id) REFERENCES dictionaries(id),
    INDEX idx_attribute_dictionary (dictionary_id)
);

CREATE TABLE category_attributes (
    category_id BIGINT NOT NULL,
    attribute_id BIGINT NOT NULL,
    PRIMARY KEY (category_id, attribute_id),
    CONSTRAINT fk_category_attributes_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE,
    CONSTRAINT fk_category_attributes_attribute FOREIGN KEY (attribute_id) REFERENCES attribute_definitions(id) ON DELETE CASCADE
);

CREATE TABLE products (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ean VARCHAR(32) NOT NULL,
    name VARCHAR(255) NOT NULL,
    category_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_products_ean UNIQUE (ean),
    CONSTRAINT ck_products_status CHECK (status IN ('DRAFT','ACTIVE')),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
    INDEX idx_products_category_status (category_id, status),
    INDEX idx_products_name (name),
    INDEX idx_products_updated_at (updated_at)
);

CREATE TABLE product_attribute_values (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    attribute_id BIGINT NOT NULL,
    text_value VARCHAR(1000) NULL,
    number_value DECIMAL(19,6) NULL,
    boolean_value BOOLEAN NULL,
    dictionary_value_id BIGINT NULL,
    CONSTRAINT fk_pav_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT fk_pav_attribute FOREIGN KEY (attribute_id) REFERENCES attribute_definitions(id),
    CONSTRAINT fk_pav_dictionary_value FOREIGN KEY (dictionary_value_id) REFERENCES dictionary_values(id),
    CONSTRAINT ck_pav_one_value CHECK (
        (text_value IS NOT NULL) + (number_value IS NOT NULL) +
        (boolean_value IS NOT NULL) + (dictionary_value_id IS NOT NULL) = 1
    ),
    CONSTRAINT uq_pav_dictionary UNIQUE (product_id, attribute_id, dictionary_value_id),
    CONSTRAINT uq_pav_number UNIQUE (product_id, attribute_id, number_value),
    CONSTRAINT uq_pav_boolean UNIQUE (product_id, attribute_id, boolean_value),
    INDEX idx_pav_product_attribute (product_id, attribute_id),
    INDEX idx_pav_dictionary_value (dictionary_value_id)
);
