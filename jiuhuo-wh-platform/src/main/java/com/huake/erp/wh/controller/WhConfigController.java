package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.support.WhSecretMask;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;

import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 系统配置 Controller
 *
 * <p>按当前登录租户隔离：读取和保存均限定在当前租户内，
 * 避免多租户共用一套配置时互相覆盖。线路配置已支持通过「外呼平台」按组织分配应用，
 * 此处保留作为未分配应用时的租户级兜底配置。</p>
 *
 * @author mcf
 */
@RestController
@RequestMapping("/wh/config")
@Api(tags = "外呼-系统配置")
public class WhConfigController {

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhAdminGuard whAdminGuard;

    @GetMapping("/list")
    @ApiOperation("配置列表（当前租户；非平台管理员对密钥类配置脱敏）")
    public BaseResult<List<WhConfig>> list() {
        Long tenantId = whPlatformResolver.currentTenantId();
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null && tenantId > 0) {
            wrapper.eq(WhConfig::getTenantId, tenantId);
        }
        wrapper.orderByAsc(WhConfig::getConfigKey);
        List<WhConfig> configs = whConfigMapper.selectList(wrapper);
        if (!whAdminGuard.isPlatformAdmin()) {
            for (WhConfig config : configs) {
                if (WhSecretMask.isSensitiveKey(config.getConfigKey())) {
                    config.setConfigValue(WhSecretMask.mask(config.getConfigValue()));
                }
            }
        }
        return BaseResult.ofSuccess(configs);
    }

    @PostMapping("/save")
    @ApiOperation("保存配置（按 configKey + 当前租户新增或更新）")
    public BaseResult<WhConfig> save(@RequestBody WhConfig config) {
        Long tenantId = whPlatformResolver.currentTenantId();
        if (tenantId != null && tenantId > 0) {
            config.setTenantId(tenantId);
        }
        config.setUpdatedTime(new Date());
        if (config.getId() == null && config.getConfigKey() != null) {
            LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhConfig::getConfigKey, config.getConfigKey());
            if (config.getTenantId() != null) {
                wrapper.eq(WhConfig::getTenantId, config.getTenantId());
            }
            wrapper.last("limit 1");
            WhConfig exist = whConfigMapper.selectOne(wrapper);
            if (exist != null) {
                config.setId(exist.getId());
            }
        }
        if (config.getId() == null) {
            whConfigMapper.insert(config);
        } else {
            whConfigMapper.updateById(config);
        }
        return BaseResult.ofSuccess(config);
    }
}
