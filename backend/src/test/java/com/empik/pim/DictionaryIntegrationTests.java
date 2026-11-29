package com.empik.pim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import com.empik.pim.api.BusinessException;
import com.empik.pim.api.DictionaryController;
import com.empik.pim.api.Dtos.DictionaryValueRequest;
import com.empik.pim.api.Dtos.DictionaryValueResponse;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DictionaryIntegrationTests {
    @Autowired DictionaryController controller;

    @Test
    void searchesLiteralTextAcrossStablePagesAndLooksUpSelectedValue() {
        var first = controller.create(1L, new DictionaryValueRequest("  Test % Alpha  "));
        var second = controller.create(1L, new DictionaryValueRequest("Test % Beta"));
        controller.create(1L, new DictionaryValueRequest("Test X Alpha"));

        var pageZero = controller.search(1L, "test %", 0, 1);
        var pageOne = controller.search(1L, "test %", 1, 1);
        assertEquals(2, pageZero.totalElements());
        assertEquals(List.of(first), pageZero.content());
        assertEquals(List.of(second), pageOne.content());
        assertEquals("Test % Alpha", controller.lookup(first.id()).value());
        assertEquals(1L, controller.lookup(first.id()).dictionaryId());
        assertTrue(controller.attributes().stream().anyMatch(attribute ->
                attribute.code().equals("brand") && attribute.dictionaryId().equals(1L)));
    }

    @Test
    void concurrentCaseVariantsLeaveOneValue() throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> createAfterSignal(" Race Example ", ready, start));
            var second = executor.submit(() -> createAfterSignal("race example", ready, start));
            boolean bothReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(bothReady);

            var responses = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertEquals(1, responses.stream().filter(status -> status == HttpStatus.CREATED).count());
            assertEquals(1, responses.stream().filter(status -> status == HttpStatus.CONFLICT).count());
        }
        var result = controller.search(1L, "race example", 0, 20);
        assertEquals(1, result.totalElements());
        assertEquals(1, result.content().stream().map(DictionaryValueResponse::id).distinct().count());
    }

    private HttpStatus createAfterSignal(String value, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            controller.create(1L, new DictionaryValueRequest(value));
            return HttpStatus.CREATED;
        } catch (BusinessException error) {
            return error.status();
        }
    }
}
