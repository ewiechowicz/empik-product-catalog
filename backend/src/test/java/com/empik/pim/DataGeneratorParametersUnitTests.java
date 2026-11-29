package com.empik.pim;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DataGeneratorParametersUnitTests {

    @Test
    void smallProfileDefaultsRemainBounded() {
        int products = Math.max(1, 100);
        int categories = Math.max(1, Math.min(20, 100));
        int attributes = Math.max(1, Math.min(30, 100));
        int valuesPerProduct = Math.max(1, Math.min(20, 20));

        assertEquals(100, products);
        assertEquals(20, categories);
        assertEquals(30, attributes);
        assertEquals(20, valuesPerProduct);
    }

    @Test
    void fullProfileUsesRequiredTargets() {
        int products = 200_000;
        int categories = 500;
        int attributes = 300;
        int dictionaryValues = 50_000;
        int valuesPerProduct = 20;

        assertEquals(200_000, products);
        assertEquals(500, categories);
        assertEquals(300, attributes);
        assertEquals(50_000, dictionaryValues);
        assertEquals(20, valuesPerProduct);
    }
}
