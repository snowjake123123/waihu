package com.huake.erp.common.context;

/**
 * 租户条件忽略上下文
 * 平台运营侧需要跨租户维护账号、应用、计费规则，或按指定租户出账时，
 * 用该上下文在极小的代码范围内临时关闭 MyBatis 租户插件，用完立即还原
 *
 * @author mcf
 * @since 2026-11-20
 */
public final class TenantIgnoreContext {

    private static final ThreadLocal<Boolean> IGNORE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private TenantIgnoreContext() {
    }

    /**
     * 设置是否忽略租户条件
     *
     * @param ignore true 忽略
     */
    public static void setIgnore(boolean ignore) {
        IGNORE.set(ignore);
    }

    /**
     * 当前是否忽略租户条件
     */
    public static boolean isIgnored() {
        return Boolean.TRUE.equals(IGNORE.get());
    }

    /**
     * 清理线程变量，避免线程复用串号
     */
    public static void clear() {
        IGNORE.remove();
    }
}
