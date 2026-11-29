package com.empik.pim.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.empik.pim.admin.DataGeneratorService.AttributeRow;

class DataGeneratorSelectionUnitTests {
    private final List<AttributeRow> attributes = IntStream.range(0, 30)
            .mapToObj(index -> new AttributeRow(index, "attr_" + index, "DICTIONARY", index == 0, false, 1L))
            .toList();

    @Test
    void normalProfilesAverageTwentyDistinctValuesAndActiveProductsIncludeTheRequiredAttribute() {
        Random random = new Random(20261129);
        int total = 0;
        for (int index = 0; index < 100; index++) {
            boolean active = index % 4 == 0;
            var selected = DataGeneratorService.selectAttributes(attributes, 20, active, random);
            assertEquals(selected.size(), selected.stream().distinct().count());
            if (active) assertTrue(selected.stream().anyMatch(AttributeRow::required));
            total += selected.size();
        }
        assertEquals(20.0, total / 100.0);
    }

    @Test
    void smallAttributePoolsTerminateAndRetainEveryApplicableValue() {
        var effective = attributes.subList(0, 1);
        assertEquals(effective, DataGeneratorService.selectAttributes(effective, 20, true, new Random(1)));
    }

    @Test
    void parentIndicesProduceAnAcyclicSixLevelFullProfileAndNestedSmallProfile() {
        assertEquals(6, maxDepth(500));
        assertEquals(3, maxDepth(20));
        assertEquals(1, maxDepth(1));
    }

    private int maxDepth(int size) {
        int maximum = 0;
        for (int index = 0; index < size; index++) {
            int depth = 1;
            int child = index;
            int parent = DataGeneratorService.parentIndex(child);
            while (parent >= 0) {
                assertTrue(parent < child);
                child = parent;
                parent = DataGeneratorService.parentIndex(child);
                depth++;
            }
            maximum = Math.max(maximum, depth);
        }
        return maximum;
    }
}
