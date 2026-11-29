INSERT INTO dictionaries(code, name) VALUES ('brand', 'Marka');
INSERT INTO dictionary_values(dictionary_id, value)
SELECT id, 'Empik' FROM dictionaries WHERE code='brand';

INSERT INTO categories(parent_id, name) VALUES (NULL, 'Elektronika');
INSERT INTO categories(parent_id, name)
SELECT id, 'Komputery' FROM categories WHERE name='Elektronika';
INSERT INTO categories(parent_id, name)
SELECT id, 'Laptopy' FROM categories WHERE name='Komputery';

INSERT INTO attribute_definitions(code, name, attribute_type, required_flag, multi_valued, dictionary_id)
VALUES ('brand', 'Marka', 'DICTIONARY', TRUE, FALSE, (SELECT id FROM dictionaries WHERE code='brand'));
INSERT INTO attribute_definitions(code, name, attribute_type, required_flag, multi_valued)
VALUES ('screen_size', 'Przekątna ekranu', 'NUMBER', FALSE, FALSE),
       ('refurbished', 'Odnowiony', 'BOOLEAN', FALSE, FALSE);

INSERT INTO category_attributes(category_id, attribute_id)
SELECT c.id, a.id FROM categories c CROSS JOIN attribute_definitions a
WHERE c.name='Elektronika' AND a.code='brand';
INSERT INTO category_attributes(category_id, attribute_id)
SELECT c.id, a.id FROM categories c CROSS JOIN attribute_definitions a
WHERE c.name='Komputery' AND a.code IN ('screen_size','refurbished');

INSERT INTO products(ean, name, category_id, status)
SELECT '5900000000001', 'Laptop demo', c.id, 'DRAFT'
FROM categories c WHERE c.name='Laptopy';

INSERT INTO product_attribute_values(product_id, attribute_id, dictionary_value_id)
SELECT p.id, a.id, dv.id
FROM products p CROSS JOIN attribute_definitions a
JOIN dictionary_values dv ON dv.value='Empik'
JOIN dictionaries d ON d.id=dv.dictionary_id AND d.code='brand'
WHERE p.ean='5900000000001' AND a.code='brand';
