package com.huake.erp.wh.service;

import com.huake.erp.wh.dao.mapper.WhLineEventMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineHealthMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.dao.mapper.WhLineNumberMapper;
import com.huake.erp.wh.dao.mapper.WhLineProbeMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAccountMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineEvent;
import com.huake.erp.wh.entity.WhLineHealth;
import com.huake.erp.wh.entity.WhLineProbe;
import com.huake.erp.wh.platform.WhPlatformFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 线路拨测与健康状态机单元测试。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhLineHealthServiceTest {

    @Mock
    private WhLineHealthMapper whLineHealthMapper;

    @Mock
    private WhLineProbeMapper whLineProbeMapper;

    @Mock
    private WhLineEventMapper whLineEventMapper;

    @Mock
    private WhLineMapper whLineMapper;

    @Mock
    private WhLineGroupMapper whLineGroupMapper;

    @Mock
    private WhPlatformAccountMapper whPlatformAccountMapper;

    @Mock
    private WhLineNumberMapper whLineNumberMapper;

    @Mock
    private WhLineSettings whLineSettings;

    @Mock
    private WhPlatformFactory whPlatformFactory;

    @Mock
    private WhLineSwitchService whLineSwitchService;

    @InjectMocks
    private WhLineHealthService whLineHealthService;

    @Test
    @DisplayName("健康状态机：首次成功、连续失败、离线、恢复稳定期")
    void stateMachineTransitions() {
        Date now = new Date();
        assertEquals(WhLineHealthService.STATE_HEALTHY, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_UNKNOWN, 0, 1, BigDecimal.ZERO, null, now, 300, 3));
        assertEquals(WhLineHealthService.STATE_DEGRADED, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_HEALTHY, 3, 0, new BigDecimal("30"), null, now, 300, 3));
        assertEquals(WhLineHealthService.STATE_OFFLINE, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_HEALTHY, 5, 0, new BigDecimal("50"), null, now, 300, 3));
        assertEquals(WhLineHealthService.STATE_OFFLINE, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_OFFLINE, 0, 2, BigDecimal.ZERO, null, now, 300, 3));
        assertEquals(WhLineHealthService.STATE_RECOVERING, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_OFFLINE, 0, 3, BigDecimal.ZERO, null, now, 300, 3));
        assertEquals(WhLineHealthService.STATE_RECOVERING, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_RECOVERING, 0, 3, BigDecimal.ZERO,
                new Date(now.getTime() - 10_000L), now, 300, 3));
        assertEquals(WhLineHealthService.STATE_HEALTHY, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_RECOVERING, 0, 3, BigDecimal.ZERO,
                new Date(now.getTime() - 400_000L), now, 300, 3));
        assertEquals(WhLineHealthService.STATE_HEALTHY, WhLineHealthService.evaluate(
                WhLineHealthService.STATE_DEGRADED, 0, 3, BigDecimal.ZERO, null, now, 300, 3));
    }

    @Test
    @DisplayName("拨测：TCP 端口可连通时落 SUCCESS 并置 HEALTHY")
    void tcpProbeSuccess() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread acceptor = new Thread(() -> {
                try (Socket ignored = server.accept()) {
                    // 接受连接即代表端口可达
                } catch (IOException ignored) {
                    // 测试结束关闭 server 时可能抛出，忽略
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();
            WhLine line = line(100L, server.getLocalPort());
            stubProbeMappers(line);

            Map<String, Object> result = whLineHealthService.probe(
                    100L, "TCP", "MANUAL", 1L, "tester", null);

            assertEquals(WhLineHealthService.RESULT_SUCCESS, result.get("result"));
            assertEquals(WhLineHealthService.STATE_HEALTHY, result.get("state"));
            server.close();
        }
    }

    @Test
    @DisplayName("拨测：TCP 端口拒绝连接时落 FAIL 并降级")
    void tcpProbeFailureDegrades() throws Exception {
        int closedPort;
        try (ServerSocket server = new ServerSocket(0)) {
            closedPort = server.getLocalPort();
        }
        WhLine line = line(101L, closedPort);
        stubProbeMappers(line);

        Map<String, Object> result = whLineHealthService.probe(
                101L, "TCP", "MANUAL", 1L, "tester", null);

        assertEquals(WhLineHealthService.RESULT_FAIL, result.get("result"));
        assertEquals(WhLineHealthService.STATE_DEGRADED, result.get("state"));
    }

    @Test
    @DisplayName("LN-D04：HTTP 200 但业务码 40001 判失败并降级")
    void httpBusinessCodeFailureDegrades() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread responder = new Thread(() -> {
                try (Socket socket = server.accept()) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        // 读完请求头
                    }
                    String body = "{\"code\":40001,\"msg\":\"invalid signature\"}";
                    String response = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                            + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length
                            + "\r\nConnection: close\r\n\r\n" + body;
                    socket.getOutputStream().write(response.getBytes(StandardCharsets.UTF_8));
                    socket.getOutputStream().flush();
                } catch (IOException ignored) {
                    // 测试收尾时忽略
                }
            });
            responder.setDaemon(true);
            responder.start();

            WhLine line = new WhLine();
            line.setId(102L);
            line.setLineCode("HTTP-102");
            line.setStatus(1);
            line.setProtocolJson("{\"healthUrl\":\"http://127.0.0.1:" + server.getLocalPort() + "/health\"}");
            stubProbeMappers(line);

            Map<String, Object> result = whLineHealthService.probe(
                    102L, "HTTP", "MANUAL", 1L, "tester", null);

            assertEquals(WhLineHealthService.RESULT_FAIL, result.get("result"));
            assertEquals("BIZ_40001", result.get("errorCode"));
            assertEquals(WhLineHealthService.STATE_DEGRADED, result.get("state"));
            server.close();
        }
    }

    @Test
    @DisplayName("LN-D05：试呼开关关闭时直接禁用，不落拨测、不影响健康")
    void testCallDisabledDoesNotTouchHealth() {
        WhLine line = line(103L, 1);
        when(whLineMapper.selectById(103L)).thenReturn(line);
        when(whLineSettings.testCallEnabled()).thenReturn(false);

        Map<String, Object> result = whLineHealthService.probe(
                103L, "TEST_CALL", "MANUAL", 1L, "tester", "13800000000");

        assertEquals("TEST_CALL_DISABLED", result.get("errorCode"));
        assertEquals(false, result.get("healthAffected"));
        verify(whLineProbeMapper, never()).insert(any(WhLineProbe.class));
        verify(whLineHealthMapper, never()).insert(any(WhLineHealth.class));
    }

    @Test
    @DisplayName("LN-D05：开关开启后试呼失败单独记录，不进入常规健康判定")
    void testCallFailureIsRecordedSeparately() {
        WhLine line = line(104L, 1);
        when(whLineMapper.selectById(104L)).thenReturn(line);
        when(whLineSettings.testCallEnabled()).thenReturn(true);
        when(whLineNumberMapper.selectOne(any())).thenReturn(null);
        when(whLineHealthMapper.selectOne(any())).thenReturn(null);
        when(whLineProbeMapper.insert(any(WhLineProbe.class))).thenAnswer(invocation -> {
            WhLineProbe probe = invocation.getArgument(0);
            probe.setId(901L);
            return 1;
        });

        Map<String, Object> result = whLineHealthService.probe(
                104L, "TEST_CALL", "MANUAL", 1L, "tester", "13800000000");

        assertEquals("TEST_CALL_NO_CALLER", result.get("errorCode"));
        assertEquals(true, result.get("testCall"));
        assertEquals(false, result.get("healthAffected"));
        verify(whLineProbeMapper).insert(any(WhLineProbe.class));
        verify(whLineHealthMapper, never()).insert(any(WhLineHealth.class));
        assertTrue(result.get("probeId") != null);
        assertFalse(result.get("state") == null);
    }

    private WhLine line(Long id, int port) {
        WhLine line = new WhLine();
        line.setId(id);
        line.setLineCode("LINE-" + id);
        line.setStatus(1);
        line.setProtocolJson("{\"host\":\"127.0.0.1\",\"port\":" + port + "}");
        return line;
    }

    private void stubProbeMappers(WhLine line) {
        when(whLineMapper.selectById(line.getId())).thenReturn(line);
        when(whLineHealthMapper.selectOne(any())).thenReturn(null);
        when(whLineHealthMapper.insert(any(WhLineHealth.class))).thenReturn(1);
        when(whLineEventMapper.selectOne(any())).thenReturn(null);
        when(whLineEventMapper.insert(any(WhLineEvent.class))).thenReturn(1);
        AtomicReference<WhLineProbe> inserted = new AtomicReference<>();
        when(whLineProbeMapper.insert(any(WhLineProbe.class))).thenAnswer(invocation -> {
            WhLineProbe probe = invocation.getArgument(0);
            probe.setId(900L);
            inserted.set(probe);
            return 1;
        });
        when(whLineProbeMapper.selectList(any())).thenAnswer(invocation -> {
            WhLineProbe probe = inserted.get();
            return probe == null ? Collections.emptyList() : Collections.singletonList(probe);
        });
    }
}
