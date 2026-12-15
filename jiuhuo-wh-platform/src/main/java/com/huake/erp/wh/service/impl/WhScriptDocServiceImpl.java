package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhScriptDocMapper;
import com.huake.erp.wh.entity.WhScriptDoc;
import com.huake.erp.wh.service.WhScriptDocService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 话术文档 Service 实现
 *
 * @author mcf
 * @since 2026-12-10
 */
@Service
public class WhScriptDocServiceImpl implements WhScriptDocService {

    private static final String STATUS_ENABLED = "ENABLED";

    private static final String STATUS_DRAFT = "DRAFT";

    private static final String VERSION_PREFIX = "v";

    /** 固定场景候选，与业务口径一致；存量话术里的自定义场景会追加在后面 */
    private static final List<String> DEFAULT_SCENES = Arrays.asList(
            "新客首呼", "老客回访", "报价跟进", "发货通知", "售后处理", "催款提醒", "活动邀约");

    @Resource
    private WhScriptDocMapper whScriptDocMapper;

    @Override
    public BaseResult<Page<WhScriptDoc>> page(Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        LambdaQueryWrapper<WhScriptDoc> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhScriptDoc::getDeleteFlag, 0);
        if (hasText(params.get("status"))) {
            wrapper.eq(WhScriptDoc::getStatus, params.get("status").toString());
        }
        if (hasText(params.get("scene"))) {
            wrapper.eq(WhScriptDoc::getScene, params.get("scene").toString());
        }
        if (hasText(params.get("keyword"))) {
            String kw = params.get("keyword").toString().trim();
            wrapper.and(w -> w.like(WhScriptDoc::getDocName, kw)
                    .or().like(WhScriptDoc::getSummary, kw)
                    .or().like(WhScriptDoc::getScene, kw));
        }
        wrapper.orderByDesc(WhScriptDoc::getUpdateTime).orderByDesc(WhScriptDoc::getCreateTime);
        Page<WhScriptDoc> page = whScriptDocMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        // 列表不返回正文，避免一次拉回几十万字话术
        for (WhScriptDoc row : page.getRecords()) {
            row.setContent(null);
        }
        return BaseResult.ofSuccess(page);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhScriptDoc> save(WhScriptDoc doc) {
        if (doc == null || !StringUtils.hasText(doc.getDocName())) {
            return BaseResult.ofFail(4600, "请输入文档名称");
        }
        SecurityUserInfo user = currentUser();
        String operatorName = user == null ? "系统" : user.getRealName();

        if (doc.getId() == null) {
            // 同租户内文档名称去重，避免同一篇话术被重复录入
            LambdaQueryWrapper<WhScriptDoc> existWrapper = new LambdaQueryWrapper<>();
            existWrapper.eq(WhScriptDoc::getDocName, doc.getDocName().trim())
                    .eq(WhScriptDoc::getDeleteFlag, 0)
                    .last("limit 1");
            if (whScriptDocMapper.selectOne(existWrapper) != null) {
                return BaseResult.ofFail(4601, "已存在同名话术文档，请换个名称或直接编辑原文档");
            }
            WhScriptDoc entity = new WhScriptDoc();
            entity.setDocName(doc.getDocName().trim());
            entity.setSummary(trim(doc.getSummary()));
            entity.setScene(StringUtils.hasText(doc.getScene()) ? doc.getScene().trim() : DEFAULT_SCENES.get(0));
            entity.setVersion(StringUtils.hasText(doc.getVersion()) ? normalizeVersion(doc.getVersion()) : VERSION_PREFIX + "1.0");
            entity.setContent(doc.getContent());
            entity.setStatus(StringUtils.hasText(doc.getStatus()) ? doc.getStatus() : STATUS_DRAFT);
            entity.setUpdateByName(operatorName);
            whScriptDocMapper.insert(entity);
            return BaseResult.ofSuccess(entity);
        }

        WhScriptDoc current = whScriptDocMapper.selectById(doc.getId());
        if (current == null) {
            return BaseResult.ofFail(4602, "话术文档不存在或已删除");
        }
        WhScriptDoc patch = new WhScriptDoc();
        patch.setId(current.getId());
        patch.setDocName(doc.getDocName().trim());
        patch.setSummary(trim(doc.getSummary()));
        if (StringUtils.hasText(doc.getScene())) {
            patch.setScene(doc.getScene().trim());
        }
        if (StringUtils.hasText(doc.getStatus())) {
            patch.setStatus(doc.getStatus());
        }
        // 正文或摘要变化才升版本：只改场景、状态不产生新版本
        boolean contentChanged = !Objects.equals(nullToEmpty(current.getContent()), nullToEmpty(doc.getContent()))
                || !Objects.equals(nullToEmpty(current.getSummary()), nullToEmpty(trim(doc.getSummary())));
        if (contentChanged) {
            patch.setContent(doc.getContent());
            patch.setVersion(nextVersion(current.getVersion()));
        }
        patch.setUpdateByName(operatorName);
        patch.setUpdateTime(new Date());
        whScriptDocMapper.updateById(patch);
        return BaseResult.ofSuccess(whScriptDocMapper.selectById(current.getId()));
    }

    @Override
    public BaseResult<WhScriptDoc> detail(Long id) {
        WhScriptDoc doc = id == null ? null : whScriptDocMapper.selectById(id);
        if (doc == null || (doc.getDeleteFlag() != null && doc.getDeleteFlag() == 1)) {
            return BaseResult.ofFail(4602, "话术文档不存在或已删除");
        }
        return BaseResult.ofSuccess(doc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhScriptDoc> copy(Long id) {
        WhScriptDoc source = id == null ? null : whScriptDocMapper.selectById(id);
        if (source == null || (source.getDeleteFlag() != null && source.getDeleteFlag() == 1)) {
            return BaseResult.ofFail(4602, "话术文档不存在或已删除");
        }
        SecurityUserInfo user = currentUser();
        String operatorName = user == null ? "系统" : user.getRealName();
        WhScriptDoc copy = new WhScriptDoc();
        copy.setDocName(uniqueCopyName(source.getDocName()));
        copy.setSummary(source.getSummary());
        copy.setScene(source.getScene());
        copy.setVersion(VERSION_PREFIX + "1.0");
        copy.setContent(source.getContent());
        // 复制出来的是草稿：确认无误后再启用，避免半成品直接出现在通话侧边栏
        copy.setStatus(STATUS_DRAFT);
        copy.setUpdateByName(operatorName);
        whScriptDocMapper.insert(copy);
        return BaseResult.ofSuccess(copy);
    }

    @Override
    public BaseResult<Integer> delete(Long id) {
        WhScriptDoc doc = id == null ? null : whScriptDocMapper.selectById(id);
        if (doc == null) {
            return BaseResult.ofFail(4602, "话术文档不存在或已删除");
        }
        WhScriptDoc patch = new WhScriptDoc();
        patch.setId(id);
        patch.setDeleteFlag(1);
        return BaseResult.ofSuccess(whScriptDocMapper.updateById(patch));
    }

    @Override
    public List<String> scenes() {
        Set<String> scenes = new LinkedHashSet<>(DEFAULT_SCENES);
        LambdaQueryWrapper<WhScriptDoc> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhScriptDoc::getDeleteFlag, 0).select(WhScriptDoc::getScene);
        for (WhScriptDoc row : whScriptDocMapper.selectList(wrapper)) {
            if (StringUtils.hasText(row.getScene())) {
                scenes.add(row.getScene().trim());
            }
        }
        return new ArrayList<>(scenes);
    }

    /**
     * 复制命名：原名 + 副本，重复复制时追加序号
     */
    private String uniqueCopyName(String name) {
        String base = (name == null ? "话术" : name) + "（副本）";
        String candidate = base;
        int index = 2;
        while (true) {
            LambdaQueryWrapper<WhScriptDoc> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhScriptDoc::getDocName, candidate).eq(WhScriptDoc::getDeleteFlag, 0).last("limit 1");
            if (whScriptDocMapper.selectOne(wrapper) == null) {
                return candidate;
            }
            candidate = base + index;
            index++;
        }
    }

    /**
     * 版本号归一：允许传 3.2 / v3.2，统一补 v 前缀
     */
    private String normalizeVersion(String raw) {
        String value = raw.trim();
        return value.startsWith(VERSION_PREFIX) ? value : VERSION_PREFIX + value;
    }

    /**
     * 次版本 +0.1，满 10 进位到整数版：v3.9 → v4.0
     */
    private String nextVersion(String current) {
        if (!StringUtils.hasText(current)) {
            return VERSION_PREFIX + "1.1";
        }
        String digits = current.trim().replace(VERSION_PREFIX, "");
        String[] parts = digits.split("\\.");
        int major = 1;
        int minor = 0;
        try {
            major = Integer.parseInt(parts[0]);
            if (parts.length > 1) {
                minor = Integer.parseInt(parts[1]);
            }
        } catch (NumberFormatException e) {
            return VERSION_PREFIX + "1.1";
        }
        minor++;
        if (minor >= 10) {
            major++;
            minor = 0;
        }
        return VERSION_PREFIX + major + "." + minor;
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasText(Object value) {
        return value != null && StringUtils.hasText(value.toString());
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
