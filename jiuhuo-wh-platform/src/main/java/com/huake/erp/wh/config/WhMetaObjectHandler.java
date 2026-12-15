package com.huake.erp.wh.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 公共字段自动填充
 * 与 ERP 主服务保持一致：插入时补租户、创建人、创建时间、逻辑删除标志，更新时补更新人与更新时间
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
public class WhMetaObjectHandler implements MetaObjectHandler {

    private static final Integer NOT_DELETED = 0;

    @Override
    public void insertFill(MetaObject metaObject) {
        SecurityUserInfo user = SecurityUtil.getUser();
        Date now = new Date();
        strictInsertFill(metaObject, "deleteFlag", Integer.class, NOT_DELETED);
        strictInsertFill(metaObject, "createTime", Date.class, now);
        strictInsertFill(metaObject, "updateTime", Date.class, now);
        if (user == null) {
            return;
        }
        strictInsertFill(metaObject, "tenantId", Long.class, user.getTenantId());
        strictInsertFill(metaObject, "createBy", Long.class, user.getUserId());
        strictInsertFill(metaObject, "updateBy", Long.class, user.getUserId());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        SecurityUserInfo user = SecurityUtil.getUser();
        strictUpdateFill(metaObject, "updateTime", Date.class, new Date());
        if (user != null) {
            strictUpdateFill(metaObject, "updateBy", Long.class, user.getUserId());
        }
    }
}
