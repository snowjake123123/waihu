package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MyBatis 映射真实解析冒烟：注解 SQL 在启动阶段由 MapperAnnotationBuilder 解析，
 * 普通 Mockito 单测不会触发 XML/script 解析，这里显式加载全部 Mapper 防止启动才暴露语法错误。
 *
 * @author mcf
 */
class WhMapperMappingParseTest {

    @Test
    @DisplayName("全部外呼 Mapper 注解 SQL 可被 MyBatis 解析")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void allMapperAnnotationsCanBeParsed() throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);

        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false) {
                    @Override
                    protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                        // Mapper 是接口，默认候选规则只收具体类，这里放开接口
                        return beanDefinition.getMetadata().isInterface()
                                && beanDefinition.getMetadata().isIndependent();
                    }
                };
        scanner.addIncludeFilter(new AssignableTypeFilter(BaseMapper.class));
        Set<BeanDefinition> candidates = scanner.findCandidateComponents("com.huake.erp.wh.dao.mapper");
        assertFalse(candidates.isEmpty(), "未扫描到任何 Mapper");

        for (BeanDefinition candidate : candidates) {
            Class<?> mapper = Class.forName(candidate.getBeanClassName());
            configuration.addMapper((Class) mapper);
        }

        assertTrue(configuration.hasStatement(
                WhCallTaskCustomerMapper.class.getName() + ".countByTaskIds"),
                "countByTaskIds 的 script SQL 未被注册");
        assertTrue(configuration.hasStatement(
                WhCallTaskCustomerMapper.class.getName() + ".claim"),
                "claim 未被注册");
    }
}
