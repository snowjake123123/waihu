package com.huake.erp.wh.support;

/**
 * 通话档案归属枚举（单一来源）
 * <p>
 * 历史上前端按 ERP 档案类型写入 {@code CARRIER / DEALINGS}，数据库注释与平台侧统计只认识
 * {@code LOGISTICS / OTHER}，同一个含义在库里出现两套取值。这里把 {@code LOGISTICS / OTHER}
 * 定为唯一写入口径：
 * <ul>
 *     <li>写入 / 查询前统一 {@link #normalize(String)}，新数据不再产生 CARRIER / DEALINGS；</li>
 *     <li>历史数据不迁移，读取与筛选时用 {@link #queryValues(String)} 同时命中新旧取值，
 *         展示用 {@link #label(String)} 兼容旧值；</li>
 *     <li>未知取值一律归入 {@code OTHER}，与历史「其他（未建档/公共外呼）」口径一致。</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-12-16
 */
public final class WhTargetType {

    /** 客户档案 */
    public static final String CUSTOMER = "CUSTOMER";

    /** 供货商档案 */
    public static final String SUPPLIER = "SUPPLIER";

    /** 承运商（物流服务商）档案 */
    public static final String LOGISTICS = "LOGISTICS";

    /** 其他：单位同事 / 服务商 / 公共外呼等未建档场景 */
    public static final String OTHER = "OTHER";

    /** 历史取值：承运商 */
    private static final String LEGACY_CARRIER = "CARRIER";

    /** 历史取值：服务商 */
    private static final String LEGACY_DEALINGS = "DEALINGS";

    private WhTargetType() {
    }

    /**
     * 归一为标准取值：CARRIER→LOGISTICS、DEALINGS→OTHER，空值与未知值→OTHER
     *
     * @param raw 原始取值
     * @return 标准取值
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return OTHER;
        }
        String value = raw.trim().toUpperCase();
        switch (value) {
            case CUSTOMER:
                return CUSTOMER;
            case SUPPLIER:
                return SUPPLIER;
            case LOGISTICS:
            case LEGACY_CARRIER:
                return LOGISTICS;
            default:
                return OTHER;
        }
    }

    /**
     * 筛选条件取值集合：标准值 + 历史别名，保证历史数据仍能被筛出来
     *
     * @param raw 前端传入的取值
     * @return 需要命中库里的取值集合
     */
    public static String[] queryValues(String raw) {
        switch (normalize(raw)) {
            case CUSTOMER:
                return new String[]{CUSTOMER};
            case SUPPLIER:
                return new String[]{SUPPLIER};
            case LOGISTICS:
                return new String[]{LOGISTICS, LEGACY_CARRIER};
            default:
                return new String[]{OTHER, LEGACY_DEALINGS};
        }
    }

    /**
     * 是否「其他」类：历史 DEALINGS 与标准 OTHER 都算
     *
     * @param raw 原始取值
     * @return true=其他
     */
    public static boolean isOther(String raw) {
        return OTHER.equals(normalize(raw));
    }

    /**
     * 展示文案（兼容历史取值）
     *
     * @param raw 原始取值
     * @return 中文文案
     */
    public static String label(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "其他";
        }
        String value = raw.trim().toUpperCase();
        switch (value) {
            case CUSTOMER:
                return "客户";
            case SUPPLIER:
                return "供货商";
            case LOGISTICS:
            case LEGACY_CARRIER:
                return "承运商";
            case LEGACY_DEALINGS:
                return "服务商";
            default:
                return "其他";
        }
    }
}
