package com.empik.pim.admin;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DataGeneratorService {
    private static final Logger log = LoggerFactory.getLogger(DataGeneratorService.class);
    private static final int DB_BATCH_SIZE = 1000;
    private static final int CATEGORY_BRANCHES = 4;

    private final JdbcTemplate jdbc;

    public DataGeneratorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record GenerationResult(String profile, int categoryCount, int attributeCount,
                                   int dictionaryValueCount, int productCount,
                                   int valuesPerProduct, long attributeValueCount,
                                   long seed, long elapsedMillis) {}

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
            categoryCount = Math.max(1, Math.min(categoryCount, 100));
            attributeCount = Math.max(1, Math.min(attributeCount, 100));
            dictionaryValueCount = Math.max(1, dictionaryValueCount);
            valuesPerProduct = Math.max(1, Math.min(valuesPerProduct, 20));
        }

        long started = System.currentTimeMillis();
        Random random = new Random(seed);

        resetDomain();
        generateDictionary(dictionaryValueCount);
        Map<Integer, Long> categoryIds = generateCategories(categoryCount);
        Map<Integer, AttributeRow> attributeIds = generateAttributes(attributeCount);
        generateCategoryAttributes(categoryIds, attributeIds);
        generateProducts(productCount, categoryIds, random);
        long pavCount = generateAttributeValues(valuesPerProduct, random);

        long elapsed = System.currentTimeMillis() - started;
        log.info("Generated PIM dataset: profile={}, categories={}, attributes={}, dictionaryValues={}, products={}, pav={}, elapsedMs={}",
                full ? "full" : "small", categoryCount, attributeCount, dictionaryValueCount,
                productCount, pavCount, elapsed);
        return new GenerationResult(full ? "full" : "small", categoryCount, attributeCount,
                dictionaryValueCount, productCount, valuesPerProduct, pavCount, seed, elapsed);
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

    private void generateDictionary(int count) {
        jdbc.update("INSERT INTO dictionaries(code,name) VALUES (?,?)", "generated", "Generated dictionary");
        Long dictionaryId = jdbc.queryForObject("SELECT id FROM dictionaries WHERE code='generated'", Long.class);

        List<Object[]> batch = new ArrayList<>(DB_BATCH_SIZE);
        for (int i = 0; i < count; i++) {
            batch.add(new Object[]{dictionaryId, String.format("VALUE-%06d", i)});
            if (batch.size() == DB_BATCH_SIZE) {
                jdbc.batchUpdate("INSERT INTO dictionary_values(dictionary_id,value) VALUES (?,?)", batch,
                        DB_BATCH_SIZE, (PreparedStatement ps, Object[] row) -> {
                            ps.setLong(1, (Long) row[0]); ps.setString(2, (String) row[1]);
                        });
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO dictionary_values(dictionary_id,value) VALUES (?,?)", batch,
                    DB_BATCH_SIZE, (PreparedStatement ps, Object[] row) -> {
                        ps.setLong(1, (Long) row[0]); ps.setString(2, (String) row[1]);
                    });
        }
    }

    private Map<Integer, Long> generateCategories(int count) {
        Map<Integer, Long> ids = new HashMap<>();
        List<Object[]> batch = new ArrayList<>();
        int width = 1;
        for (int start = 0; start < count; width *= CATEGORY_BRANCHES) {
            int end = Math.min(start + width, count);
            for (int index = start; index < end; index++) {
                int parent = parentIndex(index);
                batch.add(new Object[]{ids.get(parent), String.format("Category-%03d", index)});
            }
            jdbc.batchUpdate("INSERT INTO categories(parent_id,name) VALUES (?,?)", batch,
                    DB_BATCH_SIZE, (ps, row) -> {
                        ps.setObject(1, row[0], java.sql.Types.BIGINT);
                        ps.setString(2, (String) row[1]);
                    });
            String first = (String) batch.getFirst()[1];
            String last = (String) batch.getLast()[1];
            jdbc.query("SELECT id,name FROM categories WHERE name BETWEEN ? AND ?", rs -> {
                int index = Integer.parseInt(rs.getString("name").substring("Category-".length()));
                ids.put(index, rs.getLong("id"));
            }, first, last);
            batch.clear();
            start = end;
        }
        return ids;
    }

    static int parentIndex(int index) {
        return index == 0 ? -1 : (index - 1) / CATEGORY_BRANCHES;
    }

    record AttributeRow(long id, String code, String type, boolean required, boolean multiValued, Long dictionaryId) {}

    private Map<Integer, AttributeRow> generateAttributes(int count) {
        Map<Integer, AttributeRow> result = new HashMap<>();
        Long dictionaryId = jdbc.queryForObject("SELECT id FROM dictionaries WHERE code='generated'", Long.class);

        List<Object[]> batch = new ArrayList<>(DB_BATCH_SIZE);
        for (int i = 0; i < count; i++) {
            String code = String.format("attr_%03d", i);
            String type;
            if (i == 0) type = "DICTIONARY";
            else if (i % 4 == 0) type = "TEXT";
            else if (i % 4 == 1) type = "NUMBER";
            else if (i % 4 == 2) type = "BOOLEAN";
            else type = "DICTIONARY";
            boolean required = i == 0;
            boolean multi = i > 0 && i % 11 == 0;
            batch.add(new Object[]{code, "Generated attribute " + i, type, required, multi,
                    type.equals("DICTIONARY") ? dictionaryId : null});
        }
        jdbc.batchUpdate("INSERT INTO attribute_definitions(code,name,attribute_type,required_flag,multi_valued,dictionary_id) VALUES (?,?,?,?,?,?)",
                batch, DB_BATCH_SIZE, (PreparedStatement ps, Object[] row) -> {
                    ps.setString(1,(String)row[0]); ps.setString(2,(String)row[1]); ps.setString(3,(String)row[2]);
                    ps.setBoolean(4,(Boolean)row[3]); ps.setBoolean(5,(Boolean)row[4]);
                    if (row[5]==null) ps.setObject(6,null); else ps.setLong(6,(Long)row[5]);
                });

        jdbc.query("SELECT id,code,attribute_type,required_flag,multi_valued,dictionary_id FROM attribute_definitions", rs -> {
            int index = Integer.parseInt(rs.getString("code").substring(5));
            result.put(index,new AttributeRow(rs.getLong("id"),rs.getString("code"),rs.getString("attribute_type"),rs.getBoolean("required_flag"),rs.getBoolean("multi_valued"),rs.getObject("dictionary_id") == null ? null : rs.getLong("dictionary_id")));
        });
        return result;
    }

    private void generateCategoryAttributes(Map<Integer,Long> categoryIds, Map<Integer,AttributeRow> attributes) {
        List<Object[]> batch = new ArrayList<>(DB_BATCH_SIZE);
        for (Map.Entry<Integer,Long> entry : categoryIds.entrySet()) {
            int categoryIndex = entry.getKey();
            long categoryId = entry.getValue();
            for (int index : categoryAttributeIndices(categoryIndex, attributes.size())) {
                batch.add(new Object[]{categoryId, attributes.get(index).id()});
            }
            if(batch.size()>=DB_BATCH_SIZE) {
                jdbc.batchUpdate("INSERT IGNORE INTO category_attributes(category_id,attribute_id) VALUES (?,?)",batch,DB_BATCH_SIZE,(ps,row)->{ps.setLong(1,(Long)row[0]);ps.setLong(2,(Long)row[1]);}); batch.clear();
            }
        }
        if(!batch.isEmpty()) jdbc.batchUpdate("INSERT IGNORE INTO category_attributes(category_id,attribute_id) VALUES (?,?)",batch,DB_BATCH_SIZE,(ps,row)->{ps.setLong(1,(Long)row[0]);ps.setLong(2,(Long)row[1]);});
    }

    static List<Integer> categoryAttributeIndices(int categoryIndex, int attributeCount) {
        int common = Math.min(20, attributeCount);
        int remaining = attributeCount - common;
        int local = Math.min(10, (remaining + 1) / 2);
        List<Integer> indices = new ArrayList<>(common + local);
        for (int index = 0; index < common; index++) {
            indices.add(index);
        }
        for (int offset = 0; offset < local; offset++) {
            indices.add(common + (categoryIndex * local + offset) % remaining);
        }
        return indices;
    }

    private void generateProducts(int count, Map<Integer,Long> categoryIds, Random random) {
        List<Object[]> batch = new ArrayList<>(DB_BATCH_SIZE);
        for(int i=0;i<count;i++) {
            long categoryId = categoryIds.get(i % categoryIds.size());
            String status = random.nextInt(4) == 0 ? "ACTIVE" : "DRAFT";
            batch.add(new Object[]{String.format("EAN%015d",i),"Product "+i,categoryId,status});
            if(batch.size()==DB_BATCH_SIZE) {
                flushProductBatch(batch); batch.clear();
            }
        }
        if(!batch.isEmpty()) flushProductBatch(batch);
    }

    private void flushProductBatch(List<Object[]> batch) {
        jdbc.batchUpdate("INSERT INTO products(ean,name,category_id,status) VALUES (?,?,?,?)",batch,DB_BATCH_SIZE,(ps,row)->{
            ps.setString(1,(String)row[0]);ps.setString(2,(String)row[1]);ps.setLong(3,(Long)row[2]);ps.setString(4,(String)row[3]);
        });
    }

    private long generateAttributeValues(int valuesPerProduct, Random random) {
        long count = 0;
        long lastId = 0;
        Map<Long, List<AttributeRow>> attributesByCategory = new HashMap<>();
        List<Long> dictionaryValueIds = jdbc.queryForList("SELECT id FROM dictionary_values ORDER BY id", Long.class);
        while (true) {
            List<Map<String, Object>> products = jdbc.queryForList(
                    "SELECT id,category_id,status FROM products WHERE id>? ORDER BY id LIMIT ?", lastId, DB_BATCH_SIZE);
            if (products.isEmpty()) break;
            List<Object[]> batch = new ArrayList<>(DB_BATCH_SIZE * valuesPerProduct);
            for (Map<String, Object> product : products) {
                lastId = ((Number) product.get("id")).longValue();
                long categoryId = ((Number) product.get("category_id")).longValue();
                List<AttributeRow> effective = attributesByCategory.computeIfAbsent(categoryId, this::effectiveAttributes);
                boolean active = "ACTIVE".equals(product.get("status"));
                for (AttributeRow attribute : selectAttributes(effective, valuesPerProduct, active, random)) {
                    addPav(batch, lastId, attribute, random, dictionaryValueIds);
                }
            }
            count += batch.size();
            if (!batch.isEmpty()) flushPavBatch(batch);
        }
        return count;
    }

    static List<AttributeRow> selectAttributes(List<AttributeRow> effective, int target, boolean active, Random random) {
        List<AttributeRow> selected = new ArrayList<>();
        List<AttributeRow> candidates = new ArrayList<>();
        for (AttributeRow attribute : effective) {
            if (active && attribute.required()) selected.add(attribute);
            else candidates.add(attribute);
        }
        Collections.shuffle(candidates, random);
        int remaining = Math.clamp(target - selected.size(), 0, candidates.size());
        selected.addAll(candidates.subList(0, remaining));
        return selected;
    }

    private List<AttributeRow> effectiveAttributes(long categoryId) {
        List<Long> categoryIds=new ArrayList<>(); long current=categoryId;
        while(current>0) {
            categoryIds.add(current);
            Long parent=jdbc.queryForObject("SELECT parent_id FROM categories WHERE id=?",(rs,row)->rs.getObject(1)==null?null:rs.getLong(1),current);
            if(parent==null) break; current=parent;
        }
        List<AttributeRow> effective=new ArrayList<>(); Set<Long> seen=new HashSet<>();
        for(Long id:categoryIds) {
            List<AttributeRow> rows=jdbc.query("SELECT ad.id,ad.code,ad.attribute_type,ad.required_flag,ad.multi_valued,ad.dictionary_id FROM category_attributes ca JOIN attribute_definitions ad ON ad.id=ca.attribute_id WHERE ca.category_id=? ORDER BY ad.id",(rs,row)->new AttributeRow(rs.getLong("id"),rs.getString("code"),rs.getString("attribute_type"),rs.getBoolean("required_flag"),rs.getBoolean("multi_valued"),rs.getObject("dictionary_id")==null?null:rs.getLong("dictionary_id")),id);
            for(AttributeRow row:rows) if(seen.add(row.id())) effective.add(row);
        }
        return effective;
    }

    private void addPav(List<Object[]> batch,long productId,AttributeRow attr,Random random,List<Long> dictionaryValueIds) {
        if("TEXT".equals(attr.type())) batch.add(new Object[]{productId,attr.id(),"Generated text "+random.nextInt(100000),null,null,null});
        else if("NUMBER".equals(attr.type())) batch.add(new Object[]{productId,attr.id(),null,BigDecimal.valueOf(random.nextInt(100000)/10.0),null,null});
        else if("BOOLEAN".equals(attr.type())) batch.add(new Object[]{productId,attr.id(),null,null,random.nextBoolean(),null});
        else {
            Long dictionaryValueId=dictionaryValueIds.get(random.nextInt(dictionaryValueIds.size()));
            batch.add(new Object[]{productId,attr.id(),null,null,null,dictionaryValueId});
        }
    }

    private void flushPavBatch(List<Object[]> batch) {
        jdbc.batchUpdate("INSERT INTO product_attribute_values(product_id,attribute_id,text_value,number_value,boolean_value,dictionary_value_id) VALUES (?,?,?,?,?,?)",batch,DB_BATCH_SIZE,(ps,row)->{
            ps.setLong(1,(Long)row[0]);ps.setLong(2,(Long)row[1]);
            if(row[2]==null) ps.setObject(3,null);else ps.setString(3,(String)row[2]);
            if(row[3]==null) ps.setObject(4,null);else ps.setBigDecimal(4,(BigDecimal)row[3]);
            if(row[4]==null) ps.setObject(5,null);else ps.setBoolean(5,(Boolean)row[4]);
            if(row[5]==null) ps.setObject(6,null);else ps.setLong(6,(Long)row[5]);
        });
        batch.clear();
    }
}
