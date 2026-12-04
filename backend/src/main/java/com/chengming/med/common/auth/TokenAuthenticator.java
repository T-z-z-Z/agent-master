package com.chengming.med.common.auth;

/**
 * 会话凭证校验能力。由认证模块实现，避免公共层反向依赖业务模块。
 */
public interface TokenAuthenticator {

    CurrentUser authenticate(String token);
}
