package com.chengming.med.integration.ai;

import com.chengming.med.dto.ai.AiCallRequest;


/**
 * 模型供应商抽象。真实供应商、演示模式与测试替身均实现该接口。
 */
public interface AiProvider {

    String generate(AiCallRequest request) throws Exception;
}
