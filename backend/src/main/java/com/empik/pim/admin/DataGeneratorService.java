package com.empik.pim.admin;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.empik.pim.admin.SyntheticCatalog.Attribute;
import com.empik.pim.admin.SyntheticCatalog.Category;
import com.empik.pim.admin.SyntheticCatalog.Item;

@Service
public class DataGeneratorService {
    private static final Logger log = LoggerFactory.getLogger(DataGeneratorService.class);
    private static final int DB_BATCH_SIZE = 1000;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate productBatch;

    public DataGeneratorService(JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.productBatch = new TransactionTemplate(transactionManager);
    }

    public record GenerationResult(String profile, int categoryCount, int attributeCount,
                                   int dictionaryValueCount, int productCount,
                                   int valuesPerProduct, long attributeValueCount,
                                   long seed, long elapsedMillis) {}

    private record CategoryKey(Long parentId, String name) {}
    private record ProductSeed(Item item, int category, String status, String ean) {}

    public GenerationResult generate(String profile, int productCount,
                                     int categoryCount, int attributeCount,
                                     int dictionaryValueCount, int valuesPerProduct,
                                     long seed) {
        boolean full = "full".equalsIgnoreCase(profile);
        if (full) {
            productCount = 200_000;
            categoryCount = 500;
            attributeCount = 300;
            dictionaryValueCount = 50_000;
            valuesPerProduct = 20;
        } else {
            productCount = Math.max(1, productCount);
            categoryCount = Math.clamp(categoryCount, 1, 100);
            attributeCount = Math.clamp(attributeCount, 1, 100);
            dictionaryValueCount = Math.max(1, dictionaryValueCount);
            valuesPerProduct = Math.clamp(valuesPerProduct, 1, 20);
        }

        long started = System.nanoTime();
        Random random = new Random(seed);
        List<Category> categories = SyntheticCatalog.categories().subList(0, categoryCount);
        List<Attribute> attributes = SyntheticCatalog.attributes().subList(0, attributeCount);

        resetDomain();
        var dictionaries = SyntheticCatalog.dictionaries(dictionaryValueCount);
        Map<String, Long> dictionaryIds = generateDictionaries(dictionaries);
        Map<String, Map<String, Long>> dictionaryValues = readDictionaryValues();
        List<Long> categoryIds = generateCategories(categories);
        Map<String, Long> attributeIds = generateAttributes(attributes, dictionaryIds);
        List<List<Attribute>> applicable = assignAttributes(categories, categoryIds, attributes, attributeIds);
        long pavCount = generateProducts(productCount, dictionaryValueCount, valuesPerProduct, categories,
                categoryIds, applicable, attributeIds, dictionaryValues, random);

        int totalDictionaryValues = dictionaries.stream().mapToInt(dictionary -> dictionary.values().size()).sum();
        long elapsed = (System.nanoTime() - started) / 1_000_000;
        String name = full ? "full" : "small";
        log.info("Generated PIM dataset: profile={}, categories={}, attributes={}, dictionaryValues={}, products={}, pav={}, elapsedMs={}",
                name, categoryCount, attributeCount, totalDictionaryValues, productCount, pavCount, elapsed);
        return new GenerationResult(name, categoryCount, attributeCount, totalDictionaryValues,
                productCount, valuesPerProduct, pavCount, seed, elapsed);
    }

    private void resetDomain() {
        jdbc.update("DELETE FROM product_attribute_values");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM category_attributes");
        jdbc.update("DELETE FROM attribute_definitions");
        jdbc.update("DELETE FROM dictionary_values");
        jdbc.update("DELETE FROM dictionaries");
        jdbc.update("UPDATE categories SET parent_id = NULL WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM categories");
    }

    private Map<String, Long> generateDictionaries(List<SyntheticCatalog.Dictionary> dictionaries) {
        insert("INSERT INTO dictionaries(code,name) VALUES (?,?)",
                dictionaries.stream().map(d -> new Object[]{d.code(), d.name()}).toList());
        Map<String, Long> ids = idsByCode("SELECT code,id FROM dictionaries");
        for (var dictionary : dictionaries) {
            long dictionaryId = ids.get(dictionary.code());
            insert("INSERT INTO dictionary_values(dictionary_id,value) VALUES (?,?)",
                    dictionary.values().stream().map(value -> new Object[]{dictionaryId, value}).toList());
        }
        return ids;
    }

    private Map<String, Map<String, Long>> readDictionaryValues() {
        Map<String, Map<String, Long>> values = new HashMap<>();
        jdbc.query("""
                SELECT d.code, v.value, v.id FROM dictionary_values v
                JOIN dictionaries d ON d.id = v.dictionary_id
                """, row -> {
            values.computeIfAbsent(row.getString("code"), code -> new HashMap<>())
                    .put(row.getString("value"), row.getLong("id"));
        });
        return values;
    }

    private List<Long> generateCategories(List<Category> categories) {
        List<Long> ids = new ArrayList<>(Collections.nCopies(categories.size(), null));
        for (int depth = 1; depth <= 6; depth++) {
            List<Integer> level = new ArrayList<>();
            List<Object[]> rows = new ArrayList<>();
            for (int index = 0; index < categories.size(); index++) {
                Category category = categories.get(index);
                if (category.depth() == depth) {
                    level.add(index);
                    rows.add(new Object[]{parentId(category, ids), category.name()});
                }
            }
            if (level.isEmpty()) break;
            insert("INSERT INTO categories(parent_id,name) VALUES (?,?)", rows);
            Map<CategoryKey, Long> byPath = new HashMap<>();
            jdbc.query("SELECT id,parent_id,name FROM categories", row -> {
                byPath.put(readCategoryKey(row), row.getLong("id"));
            });
            for (int index : level) {
                Category category = categories.get(index);
                ids.set(index, byPath.get(new CategoryKey(parentId(category, ids), category.name())));
            }
        }
        return ids;
    }

    private static CategoryKey readCategoryKey(ResultSet row) throws SQLException {
        return new CategoryKey(row.getObject("parent_id", Long.class), row.getString("name"));
    }

    private static Long parentId(Category category, List<Long> ids) {
        return category.parent() < 0 ? null : ids.get(category.parent());
    }

    private Map<String, Long> generateAttributes(List<Attribute> attributes, Map<String, Long> dictionaryIds) {
        insert("""
                INSERT INTO attribute_definitions(code,name,attribute_type,required_flag,multi_valued,dictionary_id)
                VALUES (?,?,?,?,?,?)
                """, attributes.stream().map(a -> new Object[]{a.code(), a.name(), a.type(), a.required(),
                        a.multiple(), dictionaryIds.get(a.dictionary())}).toList());
        return idsByCode("SELECT code,id FROM attribute_definitions");
    }

    private List<List<Attribute>> assignAttributes(List<Category> categories, List<Long> categoryIds,
                                                   List<Attribute> attributes, Map<String, Long> attributeIds) {
        List<List<Attribute>> applicable = new ArrayList<>();
        List<Object[]> rows = new ArrayList<>();
        for (int index = 0; index < categories.size(); index++) {
            Category category = categories.get(index);
            List<Attribute> direct = SyntheticCatalog.directAttributes(category, attributes);
            for (Attribute attribute : direct) {
                rows.add(new Object[]{categoryIds.get(index), attributeIds.get(attribute.code())});
            }
            List<Attribute> effective = new ArrayList<>();
            if (category.parent() >= 0) effective.addAll(applicable.get(category.parent()));
            effective.addAll(direct);
            applicable.add(effective);
        }
        insert("INSERT INTO category_attributes(category_id,attribute_id) VALUES (?,?)", rows);
        return applicable;
    }

    private long generateProducts(int count, int models, int target, List<Category> categories,
                                  List<Long> categoryIds, List<List<Attribute>> applicable, Map<String, Long> attributeIds,
                                  Map<String, Map<String, Long>> dictionaryValues, Random random) {
        long valueCount = 0;
        List<Integer> sellable = SyntheticCatalog.sellableCategories(categories);
        for (int start = 0; start < count;) {
            int end = start + Math.min(DB_BATCH_SIZE, count - start);
            List<ProductSeed> products = new ArrayList<>(end - start);
            for (int index = start; index < end; index++) {
                int category = sellable.get(index % sellable.size());
                Item item = SyntheticCatalog.item(categories.get(category), models, random);
                products.add(new ProductSeed(item, category, random.nextInt(4) == 0 ? "ACTIVE" : "DRAFT",
                        SyntheticCatalog.ean(index)));
            }
            valueCount += productBatch.execute(status -> insertProductsAndValues(products, target, categoryIds,
                    applicable, attributeIds, dictionaryValues, random));
            start = end;
        }
        return valueCount;
    }

    private int insertProductsAndValues(List<ProductSeed> products, int target, List<Long> categoryIds,
                                        List<List<Attribute>> applicable, Map<String, Long> attributeIds,
                                        Map<String, Map<String, Long>> dictionaryValues, Random random) {
        insert("INSERT INTO products(ean,name,category_id,status) VALUES (?,?,?,?)",
                products.stream().map(p -> new Object[]{p.ean(), p.item().name(),
                        categoryIds.get(p.category()), p.status()}).toList());
        Map<String, Long> productIds = new HashMap<>();
        jdbc.query("SELECT ean,id FROM products WHERE ean BETWEEN ? AND ?", row -> {
            productIds.put(row.getString("ean"), row.getLong("id"));
        }, products.getFirst().ean(), products.getLast().ean());
        List<Object[]> rows = new ArrayList<>(products.size() * target);
        for (ProductSeed product : products) {
            addValues(rows, productIds.get(product.ean()), product, applicable.get(product.category()), target,
                    attributeIds, dictionaryValues, random);
        }
        insert("""
                INSERT INTO product_attribute_values
                    (product_id,attribute_id,text_value,number_value,boolean_value,dictionary_value_id)
                VALUES (?,?,?,?,?,?)
                """, rows);
        return rows.size();
    }

    private void addValues(List<Object[]> rows, long productId, ProductSeed product, List<Attribute> applicable,
                           int target, Map<String, Long> attributeIds, Map<String, Map<String, Long>> dictionaryValues,
                           Random random) {
        List<Attribute> candidates = applicable.stream()
                .filter(attribute -> SyntheticCatalog.appliesToItem(attribute, product.item())).toList();
        List<Attribute> chosen = selectAttributes(candidates, target, product.status().equals("ACTIVE"), random);
        int remaining = chosen.size();
        for (Attribute attribute : chosen) {
            if (remaining == 0) break;
            long attributeId = attributeIds.get(attribute.code());
            Object value = SyntheticCatalog.value(attribute, product.item(), random);
            rows.add(valueRow(productId, attributeId, attribute, value, dictionaryValues));
            remaining--;
            // Required attributes come first, so an optional second value cannot displace one.
            if (attribute.multiple() && remaining > 0 && random.nextBoolean()) {
                Object extra = SyntheticCatalog.additionalValue(attribute, product.item(), (String) value, random);
                rows.add(valueRow(productId, attributeId, attribute, extra, dictionaryValues));
                remaining--;
            }
        }
    }

    static List<Attribute> selectAttributes(List<Attribute> effective, int target, boolean active, Random random) {
        List<Attribute> required = new ArrayList<>();
        List<Attribute> optional = new ArrayList<>();
        for (Attribute attribute : effective) {
            if (active && attribute.required()) required.add(attribute);
            else optional.add(attribute);
        }
        Collections.shuffle(optional, random);
        required.addAll(optional.subList(0, Math.clamp(target - required.size(), 0, optional.size())));
        return required;
    }

    private static Object[] valueRow(long product, long id, Attribute a, Object value,
                                     Map<String, Map<String, Long>> dictionaryValues) {
        return switch (a.type()) {
            case "TEXT" -> new Object[]{product, id, value, null, null, null};
            case "NUMBER" -> new Object[]{product, id, null, value, null, null};
            case "BOOLEAN" -> new Object[]{product, id, null, null, value, null};
            case "DICTIONARY" -> new Object[]{product, id, null, null, null,
                    java.util.Objects.requireNonNull(dictionaryValues.get(a.dictionary()).get(value),
                            () -> "Unknown value in dictionary " + a.dictionary() + ": " + value)};
            default -> throw new IllegalStateException("Unknown attribute type " + a.type());
        };
    }

    private Map<String, Long> idsByCode(String sql) {
        Map<String, Long> result = new HashMap<>();
        jdbc.query(sql, row -> {
            result.put(row.getString("code"), row.getLong("id"));
        });
        return result;
    }

    private void insert(String sql, List<Object[]> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate(sql, rows, DB_BATCH_SIZE, (statement, row) -> {
            for (int i = 0; i < row.length; i++) {
                statement.setObject(i + 1, row[i]);
            }
        });
    }
}
