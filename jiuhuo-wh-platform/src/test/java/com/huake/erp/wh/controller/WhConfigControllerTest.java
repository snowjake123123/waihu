package com.huake.erp.wh.controller;

import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.auth.WhAdminGuard;
import com.huake.erp.wh.auth.WhCallbackSignatureVerifier;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.platform.WhPlatformResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 配置保存回归测试：回调密钥只允许平台管理员写全局、拒绝回写掩码值
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhConfigControllerTest {

    @Mock
    private WhConfigMapper whConfigMapper;

    @Mock
    private WhPlatformResolver whPlatformResolver;

    @Mock
    private WhAdminGuard whAdminGuard;

    @Mock
    private WhCallbackSignatureVerifier whCallbackSignatureVerifier;

    @InjectMocks
    private WhConfigController whConfigController;

    @Test
    @DisplayName("非平台管理员不能写 callback.sign.secret")
    void tenantAdminCannotSaveCallbackSecret() {
        when(whAdminGuard.isPlatformAdmin()).thenReturn(false);

        BaseResult<WhConfig> result = whConfigController.save(config("callback.sign.secret", "tenant-secret"));

        assertFalse(result.isSuccess());
        assertEquals(403, result.getCode());
        verify(whConfigMapper, never()).insert(any(WhConfig.class));
        verify(whConfigMapper, never()).updateById(any(WhConfig.class));
    }

    @Test
    @DisplayName("平台管理员保存回调密钥时强制写全局行 tenant_id=0")
    void platformAdminWritesGlobalSecretRow() {
        when(whAdminGuard.isPlatformAdmin()).thenReturn(true);
        when(whConfigMapper.selectOne(any())).thenReturn(null);

        BaseResult<WhConfig> result = whConfigController.save(config("callback.sign.secret", "global-secret"));

        assertTrue(result.isSuccess());
        ArgumentCaptor<WhConfig> captor = ArgumentCaptor.forClass(WhConfig.class);
        verify(whConfigMapper).insert(captor.capture());
        assertEquals(0L, captor.getValue().getTenantId());
        verify(whCallbackSignatureVerifier).clearCache();
    }

    @Test
    @DisplayName("非敏感键的正常星号内容不误伤")
    void nonSensitiveKeyAllowsStarValue() {
        when(whPlatformResolver.currentTenantId()).thenReturn(10L);
        when(whConfigMapper.selectOne(any())).thenReturn(null);

        BaseResult<WhConfig> result = whConfigController.save(config("workbench.banner", "活动****文案"));

        assertTrue(result.isSuccess());
        verify(whConfigMapper).insert(any(WhConfig.class));
    }

    @Test
    @DisplayName("拒绝把 **** 脱敏值原样写回")
    void maskedValueIsRejected() {
        BaseResult<WhConfig> result = whConfigController.save(config("platform.tencent.secretKey", "abcd****wxyz"));

        assertFalse(result.isSuccess());
        assertEquals(4600, result.getCode());
        verify(whConfigMapper, never()).insert(any(WhConfig.class));
        verify(whConfigMapper, never()).updateById(any(WhConfig.class));
        verify(whAdminGuard, never()).isPlatformAdmin();
    }

    @Test
    @DisplayName("平台管理员也不能把回调密钥保存为空")
    void emptyCallbackSecretIsRejected() {
        when(whAdminGuard.isPlatformAdmin()).thenReturn(true);

        BaseResult<WhConfig> result = whConfigController.save(config("callback.sign.secret", " "));

        assertFalse(result.isSuccess());
        assertEquals(4600, result.getCode());
        verify(whConfigMapper, never()).insert(any(WhConfig.class));
    }

    private WhConfig config(String key, String value) {
        WhConfig config = new WhConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        return config;
    }
}
