package com.huake.erp.wh.support;

/**
 * 号码工具：标准化、脱敏、后 8 位匹配键
 * <p>
 * 与拨号入口（WhCallController#normalizePhone）保持同一口径，避免「名单能导入、拨号报格式错误」。
 *
 * @author mcf
 * @since 2026-12-10
 */
public final class WhPhoneUtil {

    /** 脱敏占位 */
    private static final String MASK = "****";

    private WhPhoneUtil() {
    }

    /**
     * 号码标准化：去空格/横线/括号与 +86、0086、86 前缀
     *
     * @param raw 原始号码
     * @return 合法号码（手机 / 0 开头固话 / 400、800），非法返回 null
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String p = raw.replaceAll("[\\s\\-()（）]", "");
        if (p.startsWith("+86")) {
            p = p.substring(3);
        } else if (p.startsWith("0086")) {
            p = p.substring(4);
        } else if (p.length() == 13 && p.startsWith("86")) {
            p = p.substring(2);
        }
        if (p.matches("^1[3-9]\\d{9}$")) {
            return p;
        }
        if (p.matches("^0\\d{9,11}$")) {
            return p;
        }
        if (p.matches("^[48]00\\d{7}$")) {
            return p;
        }
        return null;
    }

    /**
     * 列表展示用脱敏：手机 138****8000，固话/400 保留前 4 后 4
     *
     * @param phone 标准化号码
     * @return 脱敏号码
     */
    public static String mask(String phone) {
        if (phone == null || phone.isEmpty()) {
            return "";
        }
        int len = phone.length();
        if (len == 11 && phone.startsWith("1")) {
            return phone.substring(0, 3) + MASK + phone.substring(7);
        }
        if (len > 8) {
            return phone.substring(0, 4) + MASK + phone.substring(len - 4);
        }
        if (len > 4) {
            return phone.substring(0, 2) + MASK + phone.substring(len - 2);
        }
        return MASK;
    }

    /**
     * 后 8 位匹配键：受限电话导入命中判定用等值匹配，避免对号码列做函数运算
     *
     * @param phone 标准化号码
     * @return 后 8 位
     */
    public static String suffix(String phone) {
        if (phone == null) {
            return "";
        }
        return phone.length() <= 8 ? phone : phone.substring(phone.length() - 8);
    }
}
