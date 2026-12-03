package com.example.notehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改当前登录用户名请求 DTO。
 *
 * <p>用户名必填，长度与注册接口保持一致（3-20 位）。
 * 校验规则与 RegisterDTO.username 相同。</p>
 */
@Data
public class ChangeUsernameDTO {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度必须在3到20位之间")
    private String username;
}
