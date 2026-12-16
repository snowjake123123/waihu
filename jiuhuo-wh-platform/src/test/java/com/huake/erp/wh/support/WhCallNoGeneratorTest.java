package com.huake.erp.wh.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 通话编号生成回归测试
 *
 * @author mcf
 */
class WhCallNoGeneratorTest {

    @Test
    @DisplayName("编号长度固定且不含易冲突的秒级随机后缀")
    void generatedCallNoIsStableAndUnique() {
        WhCallNoGenerator generator = new WhCallNoGenerator();
        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String callNo = generator.next();
            assertTrue(callNo.matches("^WH\\d{17}[0-9A-Z]{6}$"), "编号格式不符合预期：" + callNo);
            assertEquals(25, callNo.length());
            numbers.add(callNo);
        }
        assertEquals(2000, numbers.size());
    }
}
