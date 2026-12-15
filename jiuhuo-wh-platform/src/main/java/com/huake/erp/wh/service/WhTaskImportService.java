package com.huake.erp.wh.service;

import com.huake.erp.wh.entity.WhRestrictedPhone;
import com.huake.erp.wh.support.WhPhoneUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼任务名单批量导入
 * <p>
 * 支持 xlsx / xls / csv / txt；模板列：号码（必填）、联系人、公司名称。
 * 预览阶段完成号码校验、受限电话剔除、按号码去重，前端确认后直接把 list 并入任务名单，
 * 避免把脏数据写进 wh_call_task_customer。
 *
 * @author mcf
 * @since 2026-12-10
 */
@Service
@Slf4j
public class WhTaskImportService {

    /** 单次导入上限，防止误传大文件把服务打满 */
    private static final int MAX_ROWS = 5000;

    /** 号码表头关键字 */
    private static final List<String> PHONE_KEYS = Arrays.asList("号码", "手机", "电话", "手机号", "联系电话", "phone", "mobile", "tel");

    /** 联系人表头关键字 */
    private static final List<String> CONTACT_KEYS = Arrays.asList("联系人", "姓名", "contact", "name");

    /** 公司表头关键字 */
    private static final List<String> COMPANY_KEYS = Arrays.asList("公司", "单位", "客户", "企业", "company", "客户名称", "单位名称");

    @Resource
    private WhRestrictedPhoneService whRestrictedPhoneService;

    /**
     * 解析并预校验导入文件
     *
     * @param file             上传文件
     * @param removeRestricted 自动剔除命中受限电话的号码
     * @param dedupeByPhone    按号码去重，保留最新联系人（文件中靠后的行）
     * @return total / valid / invalid / restricted / duplicated / list
     */
    public Map<String, Object> preview(MultipartFile file, boolean removeRestricted, boolean dedupeByPhone) {
        List<RawRow> rows = readRows(file);
        List<Map<String, Object>> invalid = new ArrayList<>();
        List<Map<String, Object>> restrictedHits = new ArrayList<>();
        Map<String, Map<String, Object>> byPhone = new LinkedHashMap<>();
        Map<String, Integer> droppedCount = new HashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        Map<String, WhRestrictedPhone> restrictedMap = removeRestricted
                ? whRestrictedPhoneService.activeBySuffix()
                : new HashMap<String, WhRestrictedPhone>();

        int total = 0;
        for (RawRow raw : rows) {
            if (!StringUtils.hasText(raw.phone)) {
                if (StringUtils.hasText(raw.contactName) || StringUtils.hasText(raw.companyName)) {
                    invalid.add(rowError(raw.rowNo, raw.phone, "号码为空"));
                }
                continue;
            }
            total++;
            String phone = WhPhoneUtil.normalize(raw.phone);
            if (phone == null) {
                invalid.add(rowError(raw.rowNo, raw.phone, "号码格式不正确"));
                continue;
            }
            if (removeRestricted) {
                WhRestrictedPhone hit = restrictedMap.get(WhPhoneUtil.suffix(phone));
                if (hit != null && phone.equals(hit.getPhone())) {
                    Map<String, Object> item = new LinkedHashMap<>(4);
                    item.put("row", raw.rowNo);
                    item.put("phone", WhPhoneUtil.mask(phone));
                    item.put("contactName", raw.contactName);
                    item.put("reason", hit.getRestrictReason());
                    restrictedHits.add(item);
                    continue;
                }
            }
            Map<String, Object> contact = new LinkedHashMap<>(6);
            contact.put("row", raw.rowNo);
            contact.put("phone", phone);
            contact.put("contactName", raw.contactName == null ? "" : raw.contactName);
            contact.put("customerName", raw.companyName == null ? "" : raw.companyName);
            if (dedupeByPhone) {
                if (byPhone.containsKey(phone)) {
                    // 保留最新联系人：同号码后出现的行覆盖前面的行
                    droppedCount.merge(phone, 1, Integer::sum);
                }
                byPhone.put(phone, contact);
            } else {
                list.add(contact);
            }
        }
        if (dedupeByPhone) {
            list.addAll(byPhone.values());
        }

        List<Map<String, Object>> duplicated = new ArrayList<>(droppedCount.size());
        for (Map.Entry<String, Integer> entry : droppedCount.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>(3);
            item.put("phone", WhPhoneUtil.mask(entry.getKey()));
            item.put("dropped", entry.getValue());
            duplicated.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>(8);
        result.put("total", total);
        result.put("valid", list.size());
        result.put("invalid", invalid);
        result.put("restricted", restrictedHits);
        result.put("duplicated", duplicated);
        result.put("list", list);
        result.put("removeRestricted", removeRestricted);
        result.put("dedupeByPhone", dedupeByPhone);
        return result;
    }

    /**
     * 导入模板（xlsx）：表头 + 两行示例
     *
     * @return 文件字节
     */
    public byte[] template() {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("名单模板");
            String[] headers = {"号码", "联系人", "公司名称"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
            }
            String[][] samples = {
                    {"13800138000", "张三", "西安某某物流有限公司"},
                    {"02988886666", "李四", "某某贸易有限公司"}
            };
            for (int r = 0; r < samples.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < samples[r].length; c++) {
                    row.createCell(c).setCellValue(samples[r][c]);
                }
            }
            sheet.setColumnWidth(0, 20 * 256);
            sheet.setColumnWidth(1, 16 * 256);
            sheet.setColumnWidth(2, 34 * 256);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成导入模板失败：" + e.getMessage());
        }
    }

    /**
     * 读取文件为原始行：xlsx / xls 走 POI，csv / txt 走文本解析
     */
    private List<RawRow> readRows(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要导入的文件");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
                return readWorkbook(in);
            }
            return readText(in.readAllBytes());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.warn("导入文件解析失败: {}", e.getMessage());
            throw new IllegalArgumentException("文件解析失败，请确认是 Excel（.xlsx/.xls）或 CSV 文件");
        }
    }

    private List<RawRow> readWorkbook(InputStream in) throws Exception {
        List<RawRow> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new IllegalArgumentException("Excel 里没有可读取的工作表");
            }
            int lastRow = Math.min(sheet.getLastRowNum(), MAX_ROWS);
            ColumnMapping mapping = null;
            for (int r = sheet.getFirstRowNum(); r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                List<String> cells = new ArrayList<>(4);
                for (int c = 0; c < Math.max(3, row.getLastCellNum()); c++) {
                    cells.add(cellText(row.getCell(c)));
                }
                if (mapping == null && isHeaderRow(cells)) {
                    mapping = detectMapping(cells);
                    continue;
                }
                if (mapping == null) {
                    mapping = ColumnMapping.DEFAULT;
                }
                RawRow raw = toRawRow(r + 1, cells, mapping);
                if (raw != null) {
                    rows.add(raw);
                }
                if (rows.size() > MAX_ROWS) {
                    throw new IllegalArgumentException("单次最多导入 " + MAX_ROWS + " 个号码，请分批导入");
                }
            }
        }
        return rows;
    }

    private List<RawRow> readText(byte[] bytes) {
        String text = decode(bytes);
        List<RawRow> rows = new ArrayList<>();
        ColumnMapping mapping = null;
        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!StringUtils.hasText(line)) {
                continue;
            }
            List<String> cells = splitCsvLine(line);
            if (mapping == null && isHeaderRow(cells)) {
                mapping = detectMapping(cells);
                continue;
            }
            if (mapping == null) {
                mapping = ColumnMapping.DEFAULT;
            }
            RawRow raw = toRawRow(i + 1, cells, mapping);
            if (raw != null) {
                rows.add(raw);
            }
            if (rows.size() > MAX_ROWS) {
                throw new IllegalArgumentException("单次最多导入 " + MAX_ROWS + " 个号码，请分批导入");
            }
        }
        return rows;
    }

    private RawRow toRawRow(int rowNo, List<String> cells, ColumnMapping mapping) {
        String phone = mapping.pick(cells, mapping.phoneIndex);
        String contact = mapping.pick(cells, mapping.contactIndex);
        String company = mapping.pick(cells, mapping.companyIndex);
        if (!StringUtils.hasText(phone) && !StringUtils.hasText(contact) && !StringUtils.hasText(company)) {
            return null;
        }
        // Excel 里号码被存成数字时会变成 1.3800138E10，这里还原成整数串
        if (phone != null && phone.matches("^\\d+(\\.\\d+)?[eE]\\+?\\d+$")) {
            try {
                phone = new java.math.BigDecimal(phone).toBigInteger().toString();
            } catch (NumberFormatException ignored) {
                // 保持原值，交给号码校验拦下
            }
        }
        return new RawRow(rowNo, phone, contact, company);
    }

    private boolean isHeaderRow(List<String> cells) {
        for (String cell : cells) {
            if (!StringUtils.hasText(cell)) {
                continue;
            }
            String value = cell.trim().toLowerCase();
            for (String key : PHONE_KEYS) {
                if (value.contains(key)) {
                    return true;
                }
            }
            for (String key : CONTACT_KEYS) {
                if (value.contains(key)) {
                    return true;
                }
            }
        }
        return false;
    }

    private ColumnMapping detectMapping(List<String> header) {
        ColumnMapping mapping = new ColumnMapping();
        for (int i = 0; i < header.size(); i++) {
            String value = header.get(i) == null ? "" : header.get(i).trim().toLowerCase();
            if (mapping.phoneIndex < 0 && containsAny(value, PHONE_KEYS)) {
                mapping.phoneIndex = i;
            } else if (mapping.contactIndex < 0 && containsAny(value, CONTACT_KEYS)) {
                mapping.contactIndex = i;
            } else if (mapping.companyIndex < 0 && containsAny(value, COMPANY_KEYS)) {
                mapping.companyIndex = i;
            }
        }
        if (mapping.phoneIndex < 0) {
            mapping.phoneIndex = 0;
        }
        return mapping;
    }

    private static boolean containsAny(String value, List<String> keys) {
        for (String key : keys) {
            if (value.contains(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * CSV 行拆分：支持英文双引号包裹与逗号、制表符、分号分隔
     */
    private List<String> splitCsvLine(String line) {
        List<String> cells = new ArrayList<>(4);
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        char delimiter = line.indexOf('\t') >= 0 ? '\t' : (line.indexOf(';') >= 0 && line.indexOf(',') < 0 ? ';' : ',');
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                quoted = !quoted;
                continue;
            }
            if (!quoted && ch == delimiter) {
                cells.add(current.toString().trim());
                current.setLength(0);
                continue;
            }
            current.append(ch);
        }
        cells.add(current.toString().trim());
        return cells;
    }

    /**
     * 文本解码：优先 UTF-8（去 BOM），出现替换字符时按 GBK 重解
     */
    private String decode(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        if (text.indexOf('\uFFFD') >= 0) {
            try {
                text = new String(bytes, Charset.forName("GBK"));
            } catch (Exception ignored) {
                // 保留 UTF-8 结果
            }
        }
        return text;
    }

    private static String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        switch (type) {
            case NUMERIC:
                double value = cell.getNumericCellValue();
                if (value == Math.floor(value) && !Double.isInfinite(value)) {
                    return String.valueOf((long) value);
                }
                return String.valueOf(value);
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case STRING:
                return cell.getStringCellValue() == null ? "" : cell.getStringCellValue().trim();
            default:
                return "";
        }
    }

    private Map<String, Object> rowError(int row, String phone, String reason) {
        Map<String, Object> item = new LinkedHashMap<>(3);
        item.put("row", row);
        item.put("phone", phone == null ? "" : phone);
        item.put("reason", reason);
        return item;
    }

    /**
     * 一行原始数据
     */
    private static final class RawRow {
        private final int rowNo;
        private final String phone;
        private final String contactName;
        private final String companyName;

        private RawRow(int rowNo, String phone, String contactName, String companyName) {
            this.rowNo = rowNo;
            this.phone = phone;
            this.contactName = contactName;
            this.companyName = companyName;
        }
    }

    /**
     * 列映射：默认 0=号码 1=联系人 2=公司
     */
    private static final class ColumnMapping {
        private static final ColumnMapping DEFAULT = new ColumnMapping();

        private int phoneIndex = 0;
        private int contactIndex = 1;
        private int companyIndex = 2;

        private String pick(List<String> cells, int index) {
            if (index < 0 || index >= cells.size()) {
                return null;
            }
            return cells.get(index);
        }
    }
}
