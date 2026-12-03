package com.example.notehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改当前用户信息的请求 DTO。
 *
 * <p>昵称和邮箱均可选（不传则不修改），邮箱需符合格式。
 * 用户名和密码不在此处修改。</p>
 */
@Data
public class UpdateProfileDTO {

    @Size(max = 100, message = "昵称长度不能超过100位")
    private String nickname;

    @Email(message = "邮箱格式不正确")
    private String email;
}
