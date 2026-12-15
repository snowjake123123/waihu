package com.huake.erp.wh.platform;

import org.springframework.stereotype.Component;

/**
 * 联调用外呼平台：不产生真实呼叫，直接受理。
 *
 * <p>用于本地开发、接口联调与回归测试；通话结果由坐席在工作台点「结束通话」
 * 或由测试脚本调用 {@code /wh/call/cdr-callback} 模拟。</p>
 *
 * @author mcf
 * @since 2026-11-15
 */
@Component
public class MockCallPlatform implements WhCallPlatform {

    @Override
    public String type() {
        return "MOCK";
    }

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public String describe() {
        return "本地联调模式：不发起真实呼叫，通话结果由坐席手动结束或 CDR 回调模拟";
    }

    @Override
    public DialResult dial(DialRequest request) {
        return DialResult.ok("MOCK-" + request.getCallNo(), "联调模式已受理（未真实拨号）");
    }
}
