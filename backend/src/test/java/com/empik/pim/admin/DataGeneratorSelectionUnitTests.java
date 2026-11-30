package com.empik.pim.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.empik.pim.admin.SyntheticCatalog.Attribute;

class DataGeneratorSelectionUnitTests {
    @Test
    void fullTaxonomyHasFiveHundredCategoriesWithMeaningfulParentPaths() {
        var categories = SyntheticCatalog.categories();
        assertEquals(500, categories.size());
        assertEquals(6, categories.stream().mapToInt(SyntheticCatalog.Category::depth).max().orElseThrow());
        assertEquals(10, categories.stream().filter(category -> category.depth() == 2).count());
        Set<List<?>> siblings = new HashSet<>();
        for (int i = 0; i < categories.size(); i++) {
            var category = categories.get(i);
            assertTrue(siblings.add(List.of(category.parent(), category.name())));
            if (i == 0) {
                assertEquals(-1, category.parent());
            } else {
                assertTrue(category.parent() < i);
                var parent = categories.get(category.parent());
                assertEquals(parent.depth() + 1, category.depth());
                if (category.depth() > 2) assertEquals(parent.department(), category.department());
            }
        }
        assertTrue(categories.stream().anyMatch(category -> category.name().equals("Powieści historyczne")));
        assertTrue(categories.stream().anyMatch(category -> category.name().equals("Klocki drewniane")));
    }

    @Test
    void allFullProfileDefinitionsAreUsedAndActiveSelectionRetainsRequiredValues() {
        var categories = SyntheticCatalog.categories();
        var attributes = SyntheticCatalog.attributes();
        assertEquals(300, attributes.size());
        assertEquals(300, attributes.stream().map(Attribute::code).distinct().count());
        List<List<Attribute>> effective = new ArrayList<>();
        for (var category : categories) {
            var direct = SyntheticCatalog.directAttributes(category, attributes);
            List<Attribute> inherited = new ArrayList<>();
            if (category.parent() >= 0) inherited.addAll(effective.get(category.parent()));
            inherited.addAll(direct);
            effective.add(inherited);
        }
        Map<String, Integer> usage = new HashMap<>();
        Random random = new Random(20261129);
        var sellable = SyntheticCatalog.sellableCategories(categories);
        Set<String> coveredDepartments = new HashSet<>();
        for (int category : sellable) {
            var node = categories.get(category);
            coveredDepartments.add(node.department().code());
            var pool = effective.get(category);
            assertTrue(pool.size() >= 30 && pool.size() <= 39);
            for (int product = 0; product < 20; product++) {
                var item = SyntheticCatalog.item(node, 50_000, random);
                var candidates = pool.stream().filter(a -> SyntheticCatalog.appliesToItem(a, item)).toList();
                var selected = DataGeneratorService.selectAttributes(candidates, 20, true, random);
                assertEquals(20, selected.size());
                assertEquals(20, new HashSet<>(selected).size());
                assertTrue(selected.containsAll(pool.stream().filter(Attribute::required).toList()));
                for (var attribute : selected) usage.merge(attribute.code(), 1, Integer::sum);
            }
        }
        assertEquals(10, coveredDepartments.size());
        assertEquals(300, usage.size());
        assertTrue(usage.values().stream().allMatch(count -> count >= 10));
    }

    @Test
    void syntheticEansHaveThirteenDigitsAndValidChecksumsAtFullScale() {
        Set<String> numbers = new HashSet<>();
        assertEquals("2000000000008", SyntheticCatalog.ean(0));
        for (int index = 0; index < 200_000; index++) {
            String ean = SyntheticCatalog.ean(index);
            assertTrue(ean.startsWith("200"));
            assertEquals(13, ean.length());
            int checksum = 0;
            for (int digit = 12; digit >= 0; digit--) {
                checksum += Character.digit(ean.charAt(digit), 10) * (digit % 2 == 0 ? 1 : 3);
            }
            assertEquals(0, checksum % 10);
            assertTrue(numbers.add(ean));
        }
    }

    @Test
    void productLabelsAndTypedValuesAgreeWithTheCategoryAndSeed() {
        var categories = SyntheticCatalog.categories();
        var electronics = categories.stream().filter(c -> c.name().equals("Routery")).findFirst().orElseThrow();
        var product = SyntheticCatalog.item(electronics, 50_000, new Random(14));
        assertEquals(product, SyntheticCatalog.item(electronics, 50_000, new Random(14)));
        assertTrue(product.name().startsWith("Router "));
        assertTrue(product.name().contains(product.model()));
        assertEquals(product.model(), value("model", product));
        assertEquals(product.brand(), value("manufacturer", product));
        assertEquals(true, value("wireless", product));
        assertEquals("Wi-Fi", value("connectivity", product));
        assertEquals("Ethernet", SyntheticCatalog.additionalValue(attribute("connectivity"), product, "Wi-Fi", new Random(14)));
        var book = categories.stream().filter(c -> c.name().equals("Powieści historyczne")).findFirst().orElseThrow();
        var novel = SyntheticCatalog.item(book, 50_000, new Random(14));
        assertTrue(novel.name().contains(novel.author()));
        assertEquals(novel.author(), value("author", novel));
        assertTrue((Integer) value("pages", novel) > 0);

        var dictionaries = SyntheticCatalog.dictionaries(50_000);
        var models = dictionaries.stream().filter(d -> d.code().equals("models")).findFirst().orElseThrow();
        assertEquals(50_000, new HashSet<>(models.values()).size());
        assertTrue(models.values().contains(product.model()));
        assertTrue(dictionaries.stream().filter(d -> !d.code().equals("models")).allMatch(d -> d.values().size() < 50));
        assertFalse(SyntheticCatalog.directAttributes(electronics, SyntheticCatalog.attributes()).contains(attribute("author")));
    }

    @Test
    void smallPoolsRetainRequiredValuesEvenWhenTheTargetIsLower() {
        List<Attribute> required = List.of(attribute("brand"), attribute("author"));
        assertEquals(required, DataGeneratorService.selectAttributes(required, 1, true, new Random(1)));
        assertEquals(required, DataGeneratorService.selectAttributes(required, 20, true, new Random(1)));
    }

    private static Attribute attribute(String code) {
        return SyntheticCatalog.attributes().stream().filter(a -> a.code().equals(code)).findFirst().orElseThrow();
    }

    private static Object value(String code, SyntheticCatalog.Item item) {
        return SyntheticCatalog.value(attribute(code), item, new Random(14));
    }
}
